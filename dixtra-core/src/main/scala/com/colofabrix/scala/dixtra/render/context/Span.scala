package com.colofabrix.scala.dixtra.render.context

/**
 * The offsets of a tree in the source, from the start of its first character to the end of its last one.
 *
 * @param start The offset of the first character.
 * @param end The offset after the last character.
 */
final case class Span(start: Int, end: Int)
