package com.colofabrix.scala.dixtra.normalize

import org.scalatest.matchers.should.Matchers
import org.scalatest.wordspec.AnyWordSpec

/**
 * The token-derived facts about each line of a source: which lines start inside a multi-line token, and which hold only
 * comments.
 */
class LineLayoutSpec extends AnyWordSpec with Matchers {

  private val tripleQuote = "\"\"\""

  "the layout of a source" should {

    "mark the lines inside multi-line tokens and the lines with only comments" in {
      val input = s"val s = ${tripleQuote}a\nb$tripleQuote\n// note\n/* x\n y */ val t = 1\n"

      val expected =
        Some(
          LineLayout(
            lines = Vector(s"val s = ${tripleQuote}a", s"b$tripleQuote", "// note", "/* x", " y */ val t = 1", ""),
            insideToken = Vector(false, true, false, false, true, false),
            commentOnly = Vector(false, false, true, true, false, false),
          ),
        )

      val actual = LineLayout.of(input)

      actual shouldBe expected
    }

  }

}
