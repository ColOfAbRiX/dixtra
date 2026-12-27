package com.colofabrix.scala.dixtra

import com.colofabrix.scala.dixtra.model.*

/**
 * Formatting configuration for the dixtra formatter.
 *
 * @param maxColumn The maximum allowed line width before a construct is forced to break.
 * @param overflow What happens to what goes past `maxColumn`.
 * @param braces Where the braces go, and the brace style of each construct.
 * @param selectorChain When select chains break.
 * @param body The layout of the body after `=` and `=>`.
 * @param definitionSite The layout of the parameters of definitions: signatures.
 * @param callSite The layout of the arguments of calls.
 * @param alignment What aligns with what.
 * @param blankLines The blank lines at the edges of bodies, between definition groups and before scaladoc.
 * @param housekeeping The housekeeping of a whole file.
 * @param paths The files and directories to format.
 * @param compat213 Whether the output must also be valid Scala 2.13.
 */
final case class Config(
  maxColumn: Int,
  overflow: OverflowConfig,
  braces: BraceConfig,
  selectorChain: SelectorChainConfig,
  body: BodyConfig,
  definitionSite: DefinitionSiteConfig,
  callSite: CallSiteConfig,
  alignment: AlignmentConfig,
  blankLines: BlankLinesConfig,
  housekeeping: HousekeepingConfig,
  paths: PathsConfig,
  compat213: Boolean,
) {

  /**
   * The configuration dixtra formats with: with `compat213`, the settings that keep the output valid Scala 2.13 too,
   * whatever the other settings of this configuration say.
   */
  def effective: Config =
    if !compat213 then
      this
    else
      val effectivePolicies =
        Construct
          .values
          .map(construct => construct -> compatBracePolicy(construct))
          .toMap

      val effectiveSingleExpressions =
        BraceConfig
          .singleExprConstructs
          .map(_ -> BracePolicy.Keep)
          .toMap

      val effectiveBraces =
        BraceConfig(
          style = braces.style,
          imports = braces.imports,
          policies = effectivePolicies,
          singleExpressions = effectiveSingleExpressions,
        )

      Config(
        maxColumn = maxColumn,
        overflow = overflow,
        braces = effectiveBraces,
        selectorChain = selectorChain,
        body = compatBody,
        definitionSite = definitionSite,
        callSite = callSite,
        alignment = alignment,
        blankLines = blankLines,
        housekeeping = housekeeping,
        paths = paths,
        compat213 = compat213,
      )

  // The body settings as they are, except semicolon-separated statements, which stay as written.
  private def compatBody: BodyConfig =
    BodyConfig(
      defBody = body.defBody,
      valBody = body.valBody,
      lazyVal = body.lazyVal,
      varBody = body.varBody,
      givenAlias = body.givenAlias,
      typeDef = body.typeDef,
      assignment = body.assignment,
      namedArgument = body.namedArgument,
      lambdaArgument = body.lambdaArgument,
      lambdaBody = body.lambdaBody,
      blockArgument = body.blockArgument,
      testGroup = body.testGroup,
      testCase = body.testCase,
      ifBody = body.ifBody,
      caseBody = body.caseBody,
      tryBody = body.tryBody,
      forBody = body.forBody,
      forYield = body.forYield,
      forGuards = body.forGuards,
      whileBody = body.whileBody,
      semicolonStatements = SemicolonPolicy.Keep,
    )

  // A `package` clause stays as written: the header form is the Scala 2 form and needs no braces, so forcing them would
  // add them wherever the author did not write them. Every other construct is forced into braces, which Scala 2.13
  // needs for a multi-statement body and for the `then` and `do` forms it does not have.
  private def compatBracePolicy(construct: Construct): BracePolicy =
    construct match {
      case Construct.Package | Construct.CaseBody => BracePolicy.Keep
      case _                                      => BracePolicy.ForceBraces
    }

}

object Config {

  /**
   * The default configuration.
   */
  val default: Config =
    Config(
      maxColumn = 120,
      overflow = OverflowConfig(trailingComment = TrailingOverflow.Keep, ignoreAlignment = false),
      braces = BraceConfig.default,
      selectorChain =
        SelectorChainConfig(
          breakAtCount = 3,
          packagePrefix = ChainHeadPolicy.Keep,
          knownPackages = Nil,
          capitalisedReceiver = ChainHeadPolicy.Keep,
          receiverMinLength = 1,
          inlineChains = InlineChainPolicy.Keep,
          inFor = NestedChainPolicy.NeverBreak,
          inCall = NestedChainPolicy.NeverBreak,
          fieldPaths = FieldPathPolicy.Keep,
        ),
      body =
        BodyConfig(
          defBody = SingleBodyPolicy.Keep,
          valBody = SingleBodyPolicy.Keep,
          lazyVal = SingleBodyPolicy.Keep,
          varBody = SingleBodyPolicy.Keep,
          givenAlias = SingleBodyPolicy.Keep,
          typeDef = SingleBodyPolicy.Keep,
          assignment = SingleBodyPolicy.Keep,
          namedArgument = SingleBodyPolicy.Keep,
          lambdaArgument = SingleBodyPolicy.Keep,
          lambdaBody = SingleBodyPolicy.Keep,
          blockArgument = SingleBodyPolicy.Keep,
          testGroup = SingleBodyPolicy.Keep,
          testCase = SingleBodyPolicy.Keep,
          ifBody = MultiBodyPolicy.BreakMixed,
          caseBody = MultiBodyPolicy.BreakMixed,
          tryBody = MultiBodyPolicy.BreakMixed,
          forBody = SingleBodyPolicy.Keep,
          forYield = YieldBodyPolicy.BreakComplex,
          forGuards = GuardPolicy.AlwaysJoin,
          whileBody = SingleBodyPolicy.Keep,
          semicolonStatements = SemicolonPolicy.AlwaysBreak,
        ),
      definitionSite =
        DefinitionSiteConfig(
          groupsSeparator = GroupsSeparator.NextGroup,
          trailingCommas = TrailingCommas.Always,
        ),
      callSite =
        CallSiteConfig(
          groupsSeparator = GroupsSeparator.PreviousGroup,
          groupsBreak = GroupsBreak.LastFirst,
          trailingCommas = TrailingCommas.Always,
        ),
      alignment =
        AlignmentConfig(
          definitionGroups = List(
            Set(DefinitionKind.Val, DefinitionKind.LazyVal, DefinitionKind.Var, DefinitionKind.Def),
          ),
          operators = List("=", "+=", "-=", "*=", "/=", ":=", "++=", "%", "%%", "%%%"),
          arrows = ArrowsConfig(cases = true, pairs = true, forEnumerators = true),
          extendsClauses = true,
          namedArguments = false,
          trailingComments = false,
          scaladoc = ScaladocAlignmentConfig(tags = false),
          acrossComments = false,
          commentTags = List("FIXME:\\s*", "TODO:\\s*", "NOTE:\\s*"),
        ),
      blankLines = BlankLinesConfig.default,
      housekeeping = HousekeepingConfig(
        trimTrailingWhitespace = true,
        enforceEof = true,
        lineEnding = LineEnding.Keep,
      ),
      paths = PathsConfig.everything,
      compat213 = false,
    )

  /**
   * The default configuration with a different maximum line width.
   */
  def withMaxColumn(maxColumn: Int): Config =
    withMaxColumn(default, maxColumn)

  /**
   * The configuration with a different maximum line width.
   */
  def withMaxColumn(config: Config, maxColumn: Int): Config =
    Config(
      maxColumn = maxColumn,
      overflow = config.overflow,
      braces = config.braces,
      selectorChain = config.selectorChain,
      body = config.body,
      definitionSite = config.definitionSite,
      callSite = config.callSite,
      alignment = config.alignment,
      blankLines = config.blankLines,
      housekeeping = config.housekeeping,
      paths = config.paths,
      compat213 = config.compat213,
    )

}
