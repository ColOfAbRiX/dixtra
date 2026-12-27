package com.colofabrix.scala.dixtra.format

import com.colofabrix.scala.dixtra.*
import com.colofabrix.scala.dixtra.model.*
import com.colofabrix.scala.dixtra.model.BracePolicy.*
import com.colofabrix.scala.dixtra.testkit.FormatMatchers
import org.scalatest.matchers.should.Matchers
import org.scalatest.wordspec.AnyWordSpec

/**
 * `inline` terms and definitions: the modifier is kept and the construct under it follows the same rules as its
 * unprefixed form.
 */
class InlineSpec extends AnyWordSpec with Matchers with FormatMatchers {

  private def formatted(source: String, config: Config = Config.default): String =
    Dixtra.format(source, config) match {
      case Right(output) => output
      case Left(error)   => fail(error.getMessage)
    }

  "an inline match" should {

    "format like a match" in {
      val plain =
        """object A {
          |  inline def f(x: Int) =
          |    x match
          |      case 1=>2
          |      case _=>3
          |}
          |""".stripMargin
      val inline   = plain.replace("x match", "inline x match")
      val expected = formatted(plain).replace("x match", "inline x match")
      val actual   = formatted(inline)

      actual shouldBe expected
    }

    "keep the braceless form when braces.match is keep" in {
      val plain =
        """object A {
          |  inline def f(x: Int) =
          |    x match
          |      case 1=>2
          |      case _=>3
          |}
          |""".stripMargin
      val inline   = plain.replace("x match", "inline x match")
      val config   = withBraces(Construct.Match -> Keep)
      val expected = formatted(plain, config).replace("x match", "inline x match")
      val actual   = formatted(inline, config)

      actual shouldBe expected
    }

    "format in a chain receiver" in {
      val plain =
        """object A {
          |  inline def f(x: Int) =
          |    (x match { case 1=>2; case _=>3 }).toString
          |}
          |""".stripMargin
      val inline   = plain.replace("x match", "inline x match")
      val expected = formatted(plain).replace("x match", "inline x match")
      val actual   = formatted(inline)

      actual shouldBe expected
    }

    "format nested with a prefixed if" in {
      val plain =
        """object A {
          |  inline def f(x: Int) =
          |    if x > 0 then x match { case 1=>2; case _=>3 } else 0
          |}
          |""".stripMargin
      val inline = plain.replace("x match", "inline x match").replace("if x > 0", "inline if x > 0")
      val expected =
        formatted(plain)
          .replace("x match", "inline x match")
          .replace("if x > 0", "inline if x > 0")
      val actual = formatted(inline)

      actual shouldBe expected
    }

  }

  "an inline if" should {

    "drop the braces when braces.if is force-indent" in {
      val plain =
        """object A {
          |  inline def f(x: Int) =
          |    if (x > 0) { 1 } else { 2 }
          |}
          |""".stripMargin
      val inline   = plain.replace("if ", "inline if ")
      val expected = formatted(plain).replace("if ", "inline if ")
      val actual   = formatted(inline)

      actual shouldBe expected
    }

    "add braces when braces.if is force-braces" in {
      val plain =
        """object A {
          |  inline def f(x: Int) =
          |    if x > 0 then
          |      1
          |    else
          |      2
          |}
          |""".stripMargin
      val inline   = plain.replace("if ", "inline if ")
      val config   = withBraces(Construct.If -> ForceBraces)
      val expected = formatted(plain, config).replace("if ", "inline if ")
      val actual   = formatted(inline, config)

      actual shouldBe expected
    }

    "break a long else-if chain consistently" in {
      val plain =
        """object A {
          |  inline def f(x: Int) =
          |    if someVeryLongConditionNameThatExceedsTheLineWidthLimitNow then firstVeryLongBranchNameThatAlsoExceedsTheLimitNow() else if anotherVeryLongConditionNameThatExceedsTheLineWidthLimitNow then secondVeryLongBranchNameThatAlsoExceedsTheLimitNow() else thirdVeryLongBranchNameThatAlsoExceedsTheLimitNow()
          |}
          |""".stripMargin
      val marker   = "if someVeryLongConditionNameThatExceedsTheLineWidthLimitNow"
      val inline   = plain.replace(marker, "inline " + marker)
      val expected = formatted(plain).replace(marker, "inline " + marker)
      val actual   = formatted(inline)

      actual shouldBe expected
    }

  }

  "other inline constructs" should {

    "format an inline def signature" in {
      val plain =
        """object A {
          |  def someVeryLongMethodName(someVeryLongParameterName: Int, anotherVeryLongParameterName: Int, thirdVeryLongParameterName: Int): Int = 1
          |}
          |""".stripMargin
      val marker   = "def someVeryLongMethodName"
      val inline   = plain.replace(marker, "inline " + marker)
      val expected = formatted(plain).replace(marker, "inline " + marker)
      val actual   = formatted(inline)

      actual shouldBe expected
    }

    "format inline parameters" in {
      val plain =
        """object A {
          |  inline def f(someVeryLongParameterName: Int, anotherVeryLongParameterName: Int)(using thirdVeryLongParameterName: Int, fourthVeryLongParameterName: Int): Int = 1
          |}
          |""".stripMargin
      val marker   = "thirdVeryLongParameterName"
      val inline   = plain.replace(marker, "inline " + marker)
      val expected = formatted(plain).replace(marker, "inline " + marker)
      val actual   = formatted(inline)

      actual shouldBe expected
    }

    "format an inline val" in {
      val plain =
        """object A {
          |  val x=1
          |}
          |""".stripMargin
      val marker   = "val x"
      val inline   = plain.replace(marker, "inline " + marker)
      val expected = formatted(plain).replace(marker, "inline " + marker)
      val actual   = formatted(inline)

      actual shouldBe expected
    }

    "format inline givens and extension methods" in {
      val plain =
        """object A {
          |  given foo(using x: Int): Ordering[Int]=Ordering.Int
          |  extension (x: Int) {
          |    def f:Int=x+1
          |  }
          |}
          |""".stripMargin

      def withInline(source: String): String =
        source
          .replace("given foo", "inline given foo")
          .replace("def f", "inline def f")
      val inline   = withInline(plain)
      val expected = withInline(formatted(plain))
      val actual   = formatted(inline)

      actual shouldBe expected
    }

    "format an inline given arrow alias" in {
      val plain =
        """object A {
          |  given bar: [A] => Ordering[A] = ???
          |}
          |""".stripMargin
      val marker   = "given bar"
      val inline   = plain.replace(marker, "inline " + marker)
      val expected = formatted(plain).replace(marker, "inline " + marker)
      val actual   = formatted(inline)

      actual shouldBe expected
    }

  }

}
