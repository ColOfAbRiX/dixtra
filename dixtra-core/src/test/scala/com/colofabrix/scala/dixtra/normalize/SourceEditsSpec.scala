package com.colofabrix.scala.dixtra.normalize

import com.colofabrix.scala.dixtra.normalize.SourceEdits.Edit
import org.scalatest.matchers.should.Matchers
import org.scalatest.wordspec.AnyWordSpec
import scala.meta.dialects
import scala.meta.tokens.Token

/**
 * The text edits shared by the passes over the formatted text, and the tokenising they start from.
 */
class SourceEditsSpec extends AnyWordSpec with Matchers {

  "edited" should {

    "apply the edits computed from the tokens of the source" in {
      val input    = "val a = 1\n"
      val expected = "val b = 1\n"

      val actual =
        SourceEdits.edited(input) { tokens =>
          tokens.toList.collect { case name: Token.Ident if name.text == "a" => Edit(name.start, name.end, "b") }
        }

      actual shouldBe expected
    }

    "leave the source unchanged when computing the edits fails" in {
      val input    = "val a = 1\n"
      val expected = input
      val actual   = SourceEdits.edited(input)(_ => throw new IllegalStateException("failed"))
      actual shouldBe expected
    }

  }

  "applyEdits" should {

    "apply each distinct edit once" in {
      val input    = "abc"
      val edits    = List(Edit(0, 1, "x"), Edit(2, 3, "zz"), Edit(0, 1, "x"))
      val expected = "xbzz"
      val actual   = SourceEdits.applyEdits(input, edits)
      actual shouldBe expected
    }

  }

  "tokens" should {

    "tokenise the source with the given dialect" in {
      val input    = "f(x)"
      val expected = Some(Vector("", "f", "(", "x", ")", ""))
      val actual   = SourceEdits.tokens(input, dialects.Scala213).map(_.map(_.text))
      actual shouldBe expected
    }

  }

}
