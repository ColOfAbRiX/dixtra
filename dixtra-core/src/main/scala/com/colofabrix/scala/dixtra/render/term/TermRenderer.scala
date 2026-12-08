package com.colofabrix.scala.dixtra.render.term

import com.colofabrix.scala.dixtra.*
import com.colofabrix.scala.dixtra.doc.*
import com.colofabrix.scala.dixtra.doc.Doc.++
import com.colofabrix.scala.dixtra.model.*
import com.colofabrix.scala.dixtra.render.{ Alignment, EndMarkers }
import com.colofabrix.scala.dixtra.render.context.{ RenderContext, Span }
import scala.meta.*
import scala.meta.tokens.Token

/**
 * Renders terms (expressions) into a fully-decided [[com.colofabrix.scala.dixtra.doc.Doc]]: the routing point that
 * dispatches each term to the renderer of its construct.
 *
 * Each supported term applies the whole-construct decision: a construct stays inline unless a trigger fires
 * (author-signalled newline, forced explode, or overflow past the configured max column), in which case it explodes
 * fully. A construct whose inline form would contain a multiline child always explodes. Unsupported terms fall back to
 * a verbatim slice of their original source.
 *
 * Two safety rules apply to every construct that is rebuilt from its children:
 *   - grouping parentheses that Scalameta leaves out of a term's position are re-emitted around the rendered term
 *     (here), so precedence never changes;
 *   - if a comment sits in a gap the rebuild would drop, the term is kept verbatim (statement blocks and lists instead
 *     re-attach their comments).
 *
 * @param ctx The shared render context.
 * @param definitions Renders the definitions among the statements of a block (local `val`s and `def`s) at an indent:
 *                    None for a statement that is not a definition or must be kept as written.
 */
final class TermRenderer(ctx: RenderContext, definitions: (List[Stat], Int) => List[Option[Doc]]) {

  private val blocks         = new BlockRenderer(ctx, this, definitions)
  private val caseClauses    = new CaseClauseRenderer(ctx, this)
  private val applications   = new ApplicationRenderer(ctx, this, blocks, caseClauses)
  private val chains         = new ChainRenderer(ctx, this, applications)
  private val ifElses        = new IfElseRenderer(ctx, this)
  private val fors           = new ForRenderer(ctx, this)
  private val whiles         = new WhileRenderer(ctx, this)
  private val infixes        = new InfixRenderer(ctx, applications, chains)
  private val assigns        = new AssignRenderer(ctx, this, applications)
  private val lambdas        = new LambdaRenderer(ctx, this)
  private val interpolations = new InterpolationRenderer(ctx, this)

  /**
   * A block of statements in braces: `{`, the statements one per line at `indent`, and `}` on a line of its own, one
   * level out, with the blank lines at its edges set for `construct`.
   */
  private[render] def bracedBlock(block: Term.Block, indent: Int, construct: Construct): Doc =
    Doc.braced(blocks.statements(block, indent, ctx.config.blankLines(construct)))

  /**
   * `doc`, the rendering of `body` at `indent` in an indented region of its own (below the separator of a definition, a
   * case or a lambda), followed by the `end` marker the brace style of `body` asks for (see [[EndMarkers]]).
   */
  private[term] def withEndMarker(body: Term, doc: Doc, indent: Int): Doc =
    // A single expression whose braces the brace style drops gets the marker it will have on the next run
    val closed =
      body match {
        case block @ Term.Block((stat: Term) :: Nil) if !ctx.isParenthesized(block) => stat
        case _                                                                      => body
      }

    Option
      .unless(ctx.isParenthesized(closed))(Render.render(doc, indent))
      .flatMap(rendered => EndMarkers.marker(ctx, closed, None, rendered))
      .fold(doc)(end => doc ++ Doc.Line ++ Doc.text(end))

  /**
   * The content of a braced body of `construct` (the `if` branches, a loop body) at `indent`, with the blank lines at
   * its edges set for `construct`.
   */
  private[term] def bracedBody(body: Term, indent: Int, construct: Construct): Doc =
    val edges = ctx.config.blankLines(construct)
    body match {
      case block: Term.Block if !ctx.isParenthesized(block) && block.stats.sizeIs > 1 =>
        blocks.statements(block, indent, edges)
      case _ =>
        val doc = render(body, indent, forceExplode = false)
        if edges == BlankLinePolicy.Always then Doc.intercalate(Doc.Line, List(Doc.Empty, doc, Doc.Empty)) else doc
    }

  // An anonymous class written on one line that fits stays as written; else its members go one per line below `new A {`
  // / `new A:`, by the brace style. One with a self type, early definitions or a header over several lines is kept as
  // written.
  private def newAnonymous(n: Term.NewAnonymous, indent: Int): Doc =
    val templ  = n.templ
    val inline = ctx.ownSourceDoc(n)
    val opener =
      templ
        .body
        .stats
        .headOption
        .flatMap(first => ctx.previousSignificant(first.pos.start))

    val header = opener.map(o => ctx.slice(n.pos.start, o.start).trim)
    (opener, header) match {
      case _ if !n.pos.text.contains('\n') && ctx.fits(inline, indent) =>
        inline
      case (Some(o @ (_: Token.LeftBrace | _: Token.Colon)), Some(h))
          if !h.contains('\n') && templ.body.selfOpt.isEmpty && templ.earlyClause.isEmpty =>
        val braced  = o.is[Token.LeftBrace]
        val bodyEnd = if braced then n.pos.end - 1 else n.pos.end
        val members =
          (edges: BlankLinePolicy) => blocks.statementsIn(o.end, templ.body.stats, bodyEnd, indent + 2, edges)
        if ctx.usesBraces(Construct.NewAnonymous, braced) then
          val edges = ctx.config.blankLines(Construct.NewAnonymous)
          Doc.text(h + " {") ++ Doc.Nest(2, Doc.Line ++ members(edges)) ++ Doc.Line ++ Doc.text("}")
        else
          Doc.text(h + ":") ++ Doc.Nest(2, Doc.Line ++ members(BlankLinePolicy.Never))
      case _ =>
        inline
    }

  /**
   * A named argument `name = value` of an exploded argument list.
   */
  private[term] def namedArgument(assign: Term.Assign, indent: Int, padTo: Option[Int]): Doc =
    assigns.renderArgument(assign, indent, padTo)

  /**
   * The width of the name of a named argument when it renders on one line.
   */
  private[term] def namedArgumentWidth(assign: Term.Assign): Option[Int] =
    assigns.leftWidth(assign)

  /**
   * The width of the left operand of `a op b` when it renders on one line.
   */
  private[term] def infixLeftWidth(infix: Term.ApplyInfix, indent: Int): Option[Int] =
    infixes.leftWidth(infix, indent)

  /**
   * `a op b` on one line with its left operand padded to `padTo` columns.
   */
  private[term] def paddedInfix(infix: Term.ApplyInfix, indent: Int, padTo: Int): Option[Doc] =
    infixes.padded(infix, indent, padTo)

  /**
   * The widths of the text before each operator of `a op1 b op2 c` on one line, when its operators are all from
   * `operators`.
   */
  private[term] def infixSegments(infix: Term.ApplyInfix, indent: Int, operators: Set[String]): Option[List[Int]] =
    infixes.segments(infix, indent, operators)

  /**
   * `a op1 b op2 c` on one line with `pads` spaces added before each operator.
   */
  private[term] def paddedInfixColumns(
    infix: Term.ApplyInfix,
    indent: Int,
    operators: Set[String],
    pads: List[Int],
  ): Option[Doc] =
    infixes.paddedColumns(infix, indent, operators, pads)

  /**
   * The operator statements among `stats` (None for other statements), with the operators of adjacent one-line ones
   * aligned column by column
   * (`alignment.operators`): `x = 1` and `x += 1` alike pad their left side so
   * the operators start in the same column, and in `"a" %% "b" % "1"` the `%` aligns too. The operation that is the
   * only argument of a call statement (`addSbtPlugin("org" % "plugin" % "1.0")`) aligns as well.
   */
  def alignedAssignments(stats: List[Stat], indentOf: Stat => Int): List[Option[Doc]] =
    val operators =
      ctx
        .config
        .alignment
        .operators
        .toSet

    val rows =
      stats
        .map { stat =>
          val operation = operatorStatement(stat, operators)
          val unpadded  = operation.flatMap(o => unpaddedStatement(stat, o, indentOf(stat)))
          stat.pos.start -> OperatorRow(operation, unpadded, unpadded.flatMap(Render.flatWidth))
        }
        .toMap

    def row(stat: Stat): OperatorRow =
      rows(stat.pos.start)

    def eligible(stat: Stat): Boolean =
      row(stat).operation.isDefined && row(stat).width.isDefined

    def fitsAt(stat: Stat, pad: List[Int]): Boolean =
      row(stat).width.exists(width => ctx.fitsWidth(indentOf(stat), width + pad.sum))

    val segments =
      (stat: Stat) =>
        row(stat)
          .operation
          .flatMap {
            case OperatorStatement.Assign(assignment) =>
              assigns.leftWidth(assignment).map(List(_))
            case OperatorStatement.Infix(infix) =>
              infixSegments(infix, indentOf(stat), operators)
            case OperatorStatement.Call(_, fun, infix) =>
              infixSegments(infix, indentOf(stat), operators).map {
                case first :: rest => first + fun.length + 1 :: rest
                case Nil           => Nil
              }
            case definition: OperatorStatement.Definition =>
              definitionSegments(definition, indentOf(stat), operators)
          }
    val pads = Alignment.columnTargets(ctx, stats, Alignment.Grouping.Lines)(eligible, segments, fitsAt)

    stats
      .zip(pads)
      .map { (stat, pad) =>
        (row(stat).operation, pad) match {
          case (Some(OperatorStatement.Assign(assignment)), Some(pad)) =>
            Some(assigns.render(assignment, indentOf(stat), assigns.leftWidth(assignment).map(_ + pad.sum)))
          case (Some(OperatorStatement.Infix(infix)), Some(pad)) =>
            paddedInfixColumns(infix, indentOf(stat), operators, pad)
          case (Some(OperatorStatement.Call(_, fun, infix)), Some(pad)) =>
            paddedInfixColumns(infix, indentOf(stat), operators, pad).map { arg =>
              Doc.text(fun + "(") ++ arg ++ Doc.text(")")
            }
          case (Some(definition: OperatorStatement.Definition), Some(pad)) =>
            paddedDefinition(definition, indentOf(stat), operators, pad)
          case _ =>
            row(stat).unpadded
        }
      }

  // A statement whose operators align (see `alignedAssignments`): an assignment
  // `x = 1`, an operation `x += 1`, a call `name(a op b)` written as
  // `name(` + operation + `)`, or a definition whose right-hand side is an operation.
  private enum OperatorStatement(val term: Term) {
    case Assign(assign: Term.Assign)                                 extends OperatorStatement(assign)
    case Infix(infix: Term.ApplyInfix)                               extends OperatorStatement(infix)
    case Call(call: Term.Apply, fun: String, infix: Term.ApplyInfix) extends OperatorStatement(call)
    case Definition(stat: Stat, infix: Term.ApplyInfix, eq: Token)   extends OperatorStatement(infix)
  }

  // A statement among those `alignedAssignments` lays out: its operation if it has one, rendered without padding, and
  // the width of that on one line.
  private final case class OperatorRow(operation: Option[OperatorStatement], unpadded: Option[Doc], width: Option[Int])

  private def operatorStatement(stat: Stat, operators: Set[String]): Option[OperatorStatement] =
    stat match {
      case assign: Term.Assign if operators("=") && !ctx.isParenthesized(assign) =>
        Some(OperatorStatement.Assign(assign))
      case infix: Term.ApplyInfix if operators(infix.op.value) && !ctx.isParenthesized(infix) =>
        Some(OperatorStatement.Infix(infix))
      case call: Term.Apply =>
        callOperation(call, operators).map((fun, arg) => OperatorStatement.Call(call, fun, arg))
      case valDef: Defn.Val =>
        definitionOperation(stat, valDef.rhs, operators)
      case varDef: Defn.Var =>
        definitionOperation(stat, varDef.body, operators)
      case _ =>
        None
    }

  // A definition `val name = a op b` written on one line, whose right-hand side is an operation from `operators`.
  private def definitionOperation(stat: Stat, body: Term, operators: Set[String]): Option[OperatorStatement] =
    body match {
      case infix: Term.ApplyInfix if operators(infix.op.value) && !ctx.isParenthesized(infix) =>
        ctx
          .equalsBefore(stat.pos.start, ctx.span(infix).start)
          .map(eq => OperatorStatement.Definition(stat, infix, eq))
      case _ =>
        None
    }

  // The definition rendered without padding, for its width and as its layout when no pad applies, or None when the
  // definition is not written as the one line this lays out: a header, ` = ` and an operation on that line.
  private def unpaddedStatement(stat: Stat, operation: OperatorStatement, indent: Int): Option[Doc] =
    operation match {
      case definition: OperatorStatement.Definition =>
        val infix = definition.infix
        val rhs   = render(infix, indent, forceExplode = false)
        for
          nameWidth <- Render.flatWidth(definitionHeader(definition))
          oneLine   <- Option.when(ctx.slice(definition.eq.end, ctx.span(infix).start).trim.isEmpty)(nameWidth)
          _         <- Option.when(!ctx.slice(stat.pos.start, definition.eq.start).contains('\n'))(oneLine)
        yield
          definitionHeader(definition) ++ Doc.text(" = ") ++ rhs
      case other =>
        Some(render(other.term, indent, forceExplode = false))
    }

  // The header of the definition, from its keyword to the space before its `=`.
  private def definitionHeader(definition: OperatorStatement.Definition): Doc =
    ctx.trimmedSourceDoc(definition.stat.pos.start, definition.eq.start)

  // The widths of the definition's text before each separator: its header before the `=`, and the right-hand side
  // segments after it, shifted past the `= ` that opens the gap.
  private def definitionSegments(
    definition: OperatorStatement.Definition,
    indent: Int,
    operators: Set[String],
  ): Option[List[Int]] =
    for
      headerWidth <- Render.flatWidth(definitionHeader(definition))
      infixWidths <- infixSegments(definition.infix, indent, operators)
      widened     <- infixWidths.headOption.map(head => (head + 1) :: infixWidths.drop(1))
    yield
      (headerWidth + 1) :: widened

  // The definition with its header padded so its `=` reaches its segment and its right-hand side padded before each of
  // its operators.
  private def paddedDefinition(
    definition: OperatorStatement.Definition,
    indent: Int,
    operators: Set[String],
    pads: List[Int],
  ): Option[Doc] =
    for
      headerWidth <- Render.flatWidth(definitionHeader(definition))
      headerPad   <- pads.headOption
      infixPads   <- Option.when(pads.nonEmpty)(pads.drop(1))
      rhs         <- paddedInfixColumns(definition.infix, indent, operators, infixPads)
    yield
      val header = definitionHeader(definition)
      val target = headerWidth + headerPad
      header ++ Alignment.padding(Some(target), Some(headerWidth)) ++ Doc.text(" = ") ++ rhs

  // The name and the only argument of a call `name(a op b)` written as `name(` + argument + `)`, when the argument is
  // an operation from `operators`.
  private def callOperation(call: Term.Apply, operators: Set[String]): Option[(String, Term.ApplyInfix)] =
    (call.fun, call.argClause.values) match {
      case (fun: Term.Name, (infix: Term.ApplyInfix) :: Nil) if writtenOperation(call, infix, operators) =>
        val Span(start, end) = ctx.span(infix)
        val written          = ctx.slice(fun.pos.end, start).trim == "(" && ctx.slice(end, call.pos.end).trim == ")"
        Option.when(written)((fun.value, infix))
      case _ =>
        None
    }

  // The call is plainly written: no modifiers on its clause, no parentheses around it, no comments in its gaps, and an
  // operation among `operators`.
  private def writtenOperation(call: Term.Apply, infix: Term.ApplyInfix, operators: Set[String]): Boolean =
    val plain      = call.argClause.mod.isEmpty && !ctx.isParenthesized(call)
    val noComments = !ctx.hasGapComments(call) && !ctx.hasGapComments(call.argClause)
    plain && noComments && operators(infix.op.value)

  /**
   * Render a constructor call (`this(x, 0)`, `super(...)`) at the given indentation, its arguments laid out as those of
   * any call.
   */
  def renderInit(init: Init, indent: Int): Doc =
    val callee = ctx.sourceDoc(init.tpe)
    val column = indent + Render.flatWidth(callee).getOrElse(0)
    callee ++ applications.argumentClauses(init.argClauses.toList, indent, column)

  // Whether the only comments that a call leaves out are block comments between its function and its arguments
  // (`compute /* heavy */ (a, b)`), which move after the arguments.
  private def onlyCommentsBeforeArguments(call: Term.Apply): Boolean =
    val before   = ctx.commentsBetween(call.fun.pos.end, call.argClause.pos.start).toList
    val blocks   = before.nonEmpty && before.forall(c => !c.text.startsWith("//"))
    val argsOnly = !ctx.hasGapComments(call.argClause)
    blocks && argsOnly

  private def commentsBeforeArguments(call: Term.Apply): Doc =
    val comments = ctx.commentsBetween(call.fun.pos.end, call.argClause.pos.start).toList
    Doc.concat(ctx.commentDocs(comments).map(Doc.text(" ") ++ _))

  /**
   * Render a term at the given indentation. `forceExplode` carries an author signal from the enclosing construct (a
   * newline after `=` or `=>`).
   */
  def render(term: Term, indent: Int, forceExplode: Boolean): Doc =
    render(term, indent, forceExplode, asBody = false)

  /**
   * Render a term that is a body, after a separator (`=`, `=>`, `then`, `do`, ...): a select chain there also breaks by
   * `selector-chain.break-at-count`.
   */
  def renderBody(term: Term, indent: Int, forceExplode: Boolean): Doc =
    render(term, indent, forceExplode, asBody = true)

  private def render(term: Term, indent: Int, forceExplode: Boolean, asBody: Boolean): Doc =
    val Span(start, end) = ctx.span(term)
    if start == term.pos.start then
      renderUnwrapped(term, indent, forceExplode, asBody)
    else
      val open  = ctx.slice(start, term.pos.start)
      val close = ctx.slice(term.pos.end, end)

      if (open + close).forall(c => c == '(' || c == ')' || c.isWhitespace) then
        Doc.text(open.filterNot(_.isWhitespace)) ++
        renderUnwrapped(term, indent, forceExplode, asBody) ++
        Doc.text(close.filterNot(_.isWhitespace))
      else
        ctx.sourceDoc(term)

  private def renderUnwrapped(term: Term, indent: Int, forceExplode: Boolean, asBody: Boolean): Doc =
    term match {
      case block: Term.Block =>
        blocks.render(block, indent, forceExplode)
      case anonymous: Term.AnonymousFunction =>
        render(anonymous.body, indent, forceExplode, asBody)
      case ifTerm: Term.If =>
        ifElses.render(ifTerm, indent)
      case interpolate: Term.Interpolate =>
        interpolations.render(interpolate)
      case _ if chains.isChain(term) =>
        chains.render(term, indent, forceExplode, asBody)
      case matchTerm: Term.Match =>
        caseClauses.renderMatch(matchTerm, indent)
      case pf: Term.PartialFunction =>
        applications.operand(pf, indent)
      case call @ Term.Apply.After_4_6_0(fun: Term.Name, argClause) if onlyCommentsBeforeArguments(call) =>
        applications.render(fun, argClause, indent) ++ commentsBeforeArguments(call)
      case _ if ctx.hasGapComments(term) =>
        ctx.ownSourceDoc(term)
      case forYield: Term.ForYield =>
        fors.render(forYield, indent)
      case forLoop: Term.For =>
        fors.renderFor(forLoop, indent)
      case whileLoop: Term.While =>
        whiles.render(whileLoop, indent)
      case n: Term.NewAnonymous =>
        newAnonymous(n, indent)
      case infix: Term.ApplyInfix =>
        infixes.render(infix, indent)
      case assign: Term.Assign =>
        assigns.render(assign, indent)
      case tryTerm: Term.Try =>
        caseClauses.renderTry(tryTerm, indent)
      case fn: Term.Function =>
        lambdas.render(fn, indent)
      case Term.Apply.After_4_6_0(fun, argClause) =>
        applications.render(fun, argClause, indent)
      case tuple: Term.Tuple =>
        applications.tuple(tuple, indent)
      case _ =>
        ctx.ownSourceDoc(term)
    }

}
