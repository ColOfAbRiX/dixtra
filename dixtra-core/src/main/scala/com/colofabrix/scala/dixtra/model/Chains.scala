package com.colofabrix.scala.dixtra.model

/**
 * Whether the first selections of a chain stay together with its receiver.
 */
enum ChainHeadPolicy(val key: String) {

  /**
   * Always together, even when the author breaks the line between them.
   */
  case AlwaysJoin extends ChainHeadPolicy("always-join")

  /**
   * Together unless the author breaks the line between them.
   */
  case Keep extends ChainHeadPolicy("keep")

  /**
   * Never together: they break like any other selection.
   */
  case AlwaysBreak extends ChainHeadPolicy("always-break")

}

/**
 * When select chains break.
 *
 * @param breakAtCount A chain with at least this many selections breaks one selection per line when the author writes
 *                     it below `=` / `=>`.
 * @param namespacePath The lowercase names of a chain up to and including the first capitalised one
 *                      (`java.nio.file.Files`).
 * @param knownNamespaces The namespaces whose path starts a chain, whatever the case of their names, matched against
 *                        the leading names of the chain: a segment matches itself, `*` matches one segment, `**` any
 *                        number of them.
 * @param objectMember The first member selected on a capitalised name (`Files.exists`).
 * @param receiverMinLength A chain breaks after a receiver name at least this long; a shorter one keeps its first
 *                          selection on its line (`v.trim`), and that selection still counts towards `breakAtCount`.
 * @param inlineChains Whether a chain on the line of its `=` / `=>` breaks at `breakAtCount` selections too.
 * @param inFor Whether a chain in the enumerators of a `for` keeps the line breaks of its author.
 * @param forGuards Where a guard (`if ...`) of the enumerators of a `for` goes.
 * @param inCall Whether a chain in the arguments of a call keeps the line breaks of its author.
 * @param fieldPaths How a chain of field selections only, without any call (`config.server.http.port`), breaks.
 */
final case class SelectorChainConfig(
  breakAtCount: Int,
  namespacePath: ChainHeadPolicy,
  knownNamespaces: List[String],
  objectMember: ChainHeadPolicy,
  receiverMinLength: Int,
  inlineChains: InlineChainPolicy,
  inFor: NestedChainPolicy,
  forGuards: GuardPolicy,
  inCall: NestedChainPolicy,
  fieldPaths: FieldPathPolicy,
) {

  /**
   * The [[knownNamespaces]], parsed.
   */
  lazy val namespacePatterns: List[NamespacePattern] =
    knownNamespaces.map(NamespacePattern.parse)

}

/**
 * How a chain nested where [[SelectorChainConfig.breakAtCount]] does not apply breaks: in the enumerators of a `for`
 * (its generators, guards and value definitions, and what they hold, but not the `yield` expression or the `do` body),
 * and in the arguments of a call, positional or named (but not the bodies of the lambdas and blocks passed to it). A
 * chain there never breaks at `breakAtCount` selections, and always breaks when it does not fit.
 */
enum NestedChainPolicy(val key: String) {

  /**
   * On one line while it fits, even when the author broke it.
   */
  case NeverBreak extends NestedChainPolicy("never-break")

  /**
   * Broken where the author broke it, like any other chain.
   */
  case Keep extends NestedChainPolicy("keep")

}

/**
 * Whether a chain on the line of its `=` / `=>` breaks at [[SelectorChainConfig.breakAtCount]] selections.
 */
enum InlineChainPolicy(val key: String) {

  /**
   * On one line while it fits.
   */
  case Keep extends InlineChainPolicy("keep")

  /**
   * One selection per line from `break-at-count` selections, like a chain below the `=` / `=>`.
   */
  case BreakAtCount extends InlineChainPolicy("break-at-count")

}

/**
 * How a chain of field selections only (`config.server.http.port`) breaks: no argument clause, type argument, operator
 * or lambda anywhere in it, so a single call (`config.server.port()`) makes it a select chain like any other. In the
 * enumerators of a `for` and in the arguments of a call, [[SelectorChainConfig.inFor]] and
 * [[SelectorChainConfig.inCall]] decide instead. A field path always breaks when it does not fit.
 */
enum FieldPathPolicy(val key: String) {

  /**
   * On one line while it fits, even when the author broke it.
   */
  case NeverBreak extends FieldPathPolicy("never-break")

  /**
   * Never broken at `break-at-count` selections: broken only where the author broke it.
   */
  case Keep extends FieldPathPolicy("keep")

  /**
   * One selection per line from `break-at-count` selections, like any other select chain.
   */
  case BreakAtCount extends FieldPathPolicy("break-at-count")

}
