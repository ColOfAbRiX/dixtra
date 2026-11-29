package com.colofabrix.scala.dixtra.model

/**
 * A known namespace of a select chain: a pattern of dotted name segments, matched against the leading names of the
 * chain. A segment matches the name equal to it, `*` matches exactly one name, `**` any number of them. A pattern with
 * an empty segment matches nothing.
 */
final case class NamespacePattern(segments: List[String]) {

  /**
   * How many leading names [[covered]] covers, the longest match first, or `None` when it matches no prefix.
   */
  def covered(names: List[String]): Option[Int] =
    if segments.isEmpty || segments.exists(_.isEmpty) then
      None
    else
      (names.size to 1 by -1).find(count => matches(segments, names.take(count)))

  private def matches(pattern: List[String], names: List[String]): Boolean =
    pattern match {
      case Nil =>
        names.isEmpty
      case "**" :: rest =>
        (0 to names.size).exists(taken => matches(rest, names.drop(taken)))
      case "*" :: rest =>
        names match {
          case _ :: tail => matches(rest, tail)
          case Nil       => false
        }
      case segment :: rest =>
        names match {
          case name :: tail if name == segment => matches(rest, tail)
          case _                               => false
        }
    }

}

object NamespacePattern {

  /**
   * The pattern written as dotted segments.
   */
  def parse(pattern: String): NamespacePattern =
    NamespacePattern(pattern.split("\\.", -1).toList)

  /**
   * The longest prefix of `names` covered by one of `patterns`, or `None` when none of them matches.
   */
  def covered(patterns: List[NamespacePattern], names: List[String]): Option[Int] =
    patterns.flatMap(_.covered(names)).maxOption

}
