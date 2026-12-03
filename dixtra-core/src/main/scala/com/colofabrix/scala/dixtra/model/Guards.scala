package com.colofabrix.scala.dixtra.model

/**
 * Where a guard (`if ...`) of the enumerators of a `for` goes.
 */
enum GuardPolicy(val key: String) {

  /**
   * After the enumerator before it, on that line, when the line still fits.
   */
  case AlwaysJoin extends GuardPolicy("always-join")

  /**
   * Where the author wrote it: after the enumerator when it is on its line, on a line of its own otherwise.
   */
  case Keep extends GuardPolicy("keep")

  /**
   * On a line of its own, even when it would fit after the enumerator before it.
   */
  case AlwaysBreak extends GuardPolicy("always-break")

}
