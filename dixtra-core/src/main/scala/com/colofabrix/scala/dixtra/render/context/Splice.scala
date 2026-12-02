package com.colofabrix.scala.dixtra.render.context

/**
 * A slice of the source replaced by its rendering.
 *
 * @param start The offset where the slice starts.
 * @param end The offset where the slice ends.
 * @param render The rendering of the slice, given the source column of its start.
 */
final case class Splice(start: Int, end: Int, render: Int => String)
