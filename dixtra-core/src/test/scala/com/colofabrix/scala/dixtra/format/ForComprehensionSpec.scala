package com.colofabrix.scala.dixtra.format

import com.colofabrix.scala.dixtra.*
import com.colofabrix.scala.dixtra.model.*
import com.colofabrix.scala.dixtra.testkit.FormatMatchers
import org.scalatest.matchers.should.Matchers
import org.scalatest.wordspec.AnyWordSpec

/**
 * for-comprehensions: a multiline `for ... yield` puts its enumerators one per line and never adds braces: a braced
 * `for` keeps its braces, a braceless one stays braceless. The yield expression follows `body.for-yield`
 * (`break-complex` by default): on the `yield` line without braces, or below `yield`, inside braces only when the
 * (`break-complex` by default): on the `yield` line without braces, or below `yield`, inside braces only when the
 * author wrote them. A `for` written on one line that fits is kept as written, and so is a `for` loop without `yield`.
 */
class ForComprehensionSpec extends AnyWordSpec with Matchers with FormatMatchers {

  "a braceless multiline for-yield" should {

    "stay braceless and keep a yield expression on the yield line with body.for-yield = keep" in {
      val input =
        """def f =
          |  for
          |    tree <- parse(lf)
          |    formatted <- render(lf, tree, config)
          |    verified <- verify(lf, tree, formatted)
          |  yield if crlf then verified.replace("\n", "\r\n") else verified
          |""".stripMargin

      val expected =
        """def f =
          |  for
          |    tree      <- parse(lf)
          |    formatted <- render(lf, tree, config)
          |    verified  <- verify(lf, tree, formatted)
          |  yield if crlf then verified.replace("\n", "\r\n") else verified
          |""".stripMargin

      input should formatTo(expected, withBody(_.copy(forYield = YieldBodyPolicy.Keep)))
    }

    "keep the yield of a single variable on the yield line" in {
      val input =
        """def f =
          |  for
          |    tree <- parse(lf)
          |    verified <- verify(lf, tree)
          |  yield verified
          |""".stripMargin

      val expected =
        """def f =
          |  for
          |    tree     <- parse(lf)
          |    verified <- verify(lf, tree)
          |  yield verified
          |""".stripMargin

      input should formatTo(expected)
    }

    "keep the yield of a literal on the yield line" in {
      val input =
        """def f =
          |  for
          |    a <- xs
          |    b <- ys
          |  yield ()
          |
          |def g =
          |  for
          |    a <- xs
          |    b <- ys
          |  yield "done"
          |""".stripMargin

      val expected = input

      input should formatTo(expected)
    }

    "keep a path of plain names on the yield line" in {
      val input =
        """def f =
          |  for
          |    a <- xs
          |    b <- ys
          |  yield ExitCode.Success
          |""".stripMargin

      val expected = input

      input should formatTo(expected)
    }

    "keep a call below yield where the author wrote it" in {
      val input =
        """def f =
          |  for
          |    a <- xs
          |    b <- ys
          |  yield
          |    a.combine(b)
          |""".stripMargin

      val expected = input

      input should formatTo(expected)
    }

    "keep value definitions and guards as enumerators" in {
      val input =
        """def f =
          |  for
          |    a <- xs
          |    b = a + 1
          |    if b > 2
          |  yield b
          |""".stripMargin

      val expected =
        """def f =
          |  for
          |    a <- xs
          |    b  = a + 1 if b > 2
          |  yield b
          |""".stripMargin

      input should formatTo(expected)
    }

    "keep a guard on its own line with for-guards = keep" in {
      val input = "def f =\n  for\n    a <- xs\n    b = a + 1\n    if b > 2\n  yield b\n"
      val expected =
        """def f =
          |  for
          |    a <- xs
          |    b  = a + 1
          |         if b > 2
          |  yield b
          |""".stripMargin

      input should formatTo(expected, withSelectorChain(_.copy(forGuards = GuardPolicy.Keep)))
    }

    "put a yield block below yield without braces" in {
      val input =
        """def f =
          |  for
          |    a <- xs
          |  yield
          |    val b = a + 1
          |    b * 2
          |""".stripMargin

      val expected = input

      input should formatTo(expected)
    }

  }

  "a braced multiline for-yield with for-yield = keep" should {

    "be stable with a braced yield block" in {
      val input =
        """def f =
          |  for {
          |    a <- xs
          |    b <- ys
          |  } yield {
          |    a + b
          |  }
          |""".stripMargin

      val expected = input

      input should formatTo(expected, withBraces(Construct.ForYield -> BracePolicy.Keep))
    }

    "keep a yield expression on the yield line without adding braces" in {
      val input =
        """def f =
          |  for {
          |    a <- xs
          |    b <- ys
          |  } yield a + b
          |""".stripMargin
      val config = withBraces(Construct.ForYield -> BracePolicy.Keep)

      val expected = input

      input should formatTo(expected, withBody(_.copy(forYield = YieldBodyPolicy.Keep), config))
    }

    "take a braced yield out of its braces onto the yield line with body.for-yield = join" in {
      val input =
        """def f =
          |  for {
          |    a <- xs
          |    b <- ys
          |  } yield {
          |    ()
          |  }
          |""".stripMargin

      val config = withBraces(Construct.ForYield -> BracePolicy.Keep)

      val expected =
        """def f =
          |  for {
          |    a <- xs
          |    b <- ys
          |  } yield ()
          |""".stripMargin

      input should formatTo(expected, withBody(_.copy(forYield = YieldBodyPolicy.AlwaysJoin), config))
    }

    "put enumerators sharing a line on their own lines" in {
      val input =
        """def f =
          |  for {
          |    a <- xs; b <- ys
          |  } yield a
          |""".stripMargin

      val expected =
        """def f =
          |  for {
          |    a <- xs
          |    b <- ys
          |  } yield a
          |""".stripMargin

      input should formatTo(expected, withBraces(Construct.ForYield -> BracePolicy.Keep))
    }

  }

  "a for-yield on one line" should {

    "stay as written" in {
      val input =
        """def f = for x <- xs yield x
          |def g = for (x <- xs) yield x * 2
          |""".stripMargin

      val expected = input

      input should formatTo(expected)
    }

  }

  "a multiline for-yield in parentheses" should {

    "stay as written" in {
      val input =
        """def f =
          |  for (a <- xs;
          |        b <- ys) yield a + b
          |""".stripMargin

      val expected = input

      input should formatTo(expected)
    }

  }

  "a for loop without yield" should {

    "stay as written" in {
      val input =
        """def f =
          |  for
          |    a <- xs
          |    b <- ys
          |  do println(a + b)
          |""".stripMargin

      val expected = input

      input should formatTo(expected)
    }

  }

  "a multiline for loop written with parentheses" should {

    val loop =
      """def f =
        |  for ((h, f) <- tests) {
        |    val header = h
        |    val font   = f
        |    check(header)
        |    check(font)
        |  }
        |""".stripMargin

    "go braceless by default" in {
      val input = loop

      val expected =
        """def f =
          |  for (h, f) <- tests do
          |    val header = h
          |    val font   = f
          |    check(header)
          |    check(font)
          |""".stripMargin

      input should formatStablyTo(expected)
    }

    "keep its parentheses with compat213" in {
      val input = loop

      val expected = loop

      val config = Config.default.copy(compat213 = true)

      input should formatStablyTo(expected, config)
    }

    "keep its parentheses with braces.for = keep" in {
      val input = loop

      val expected = loop

      input should formatStablyTo(expected, withBraces(Construct.For -> BracePolicy.Keep))
    }

    "keep its parentheses with braces.for = force-braces" in {
      val input = loop

      val expected = loop

      input should formatStablyTo(expected, withBraces(Construct.For -> BracePolicy.ForceBraces))
    }

    "keep a single generator in parentheses with compat213" in {
      val input =
        """object A {
          |  def f =
          |    for (x <- xs) {
          |      a(x)
          |      b(x)
          |    }
          |}
          |""".stripMargin

      val expected = input

      val config = Config.default.copy(compat213 = true)

      input should formatStablyTo(expected, config)
    }

    "keep several generators on one line while they fit" in {
      val input =
        """def f =
          |  for (h <- headers; p <- h.params) {
          |    check(h)
          |    check(p)
          |  }
          |""".stripMargin

      val expected = input

      input should formatStablyTo(expected, withBraces(Construct.For -> BracePolicy.Keep))
    }

    "keep a guard on the line of its generator" in {
      val input =
        """def f =
          |  for (x <- xs if x > 0; y <- ys) {
          |    check(x)
          |    check(y)
          |  }
          |""".stripMargin

      val expected = input

      input should formatStablyTo(expected, withBraces(Construct.For -> BracePolicy.Keep))
    }

    "keep a body written below without braces" in {
      val input =
        """def f =
          |  for (x <- xs)
          |    println(x)
          |""".stripMargin

      val expected = input

      input should formatStablyTo(expected, withBraces(Construct.For -> BracePolicy.Keep))
    }

    "put a body written below in braces with braces.for = force-braces" in {
      val input =
        """def f =
          |  for (x <- xs)
          |    println(x)
          |""".stripMargin

      val expected =
        """def f =
          |  for (x <- xs) {
          |    println(x)
          |  }
          |""".stripMargin

      input should formatStablyTo(expected, withBraces(Construct.For -> BracePolicy.ForceBraces))
    }

    "go to the braces form when its enumerators do not fit on one line" in {
      val input =
        """def f =
          |  for (header <- fontFile.headerLines; parameter <- header.parameters if parameter.nonEmpty) {
          |    check(header)
          |    check(parameter)
          |  }
          |""".stripMargin

      val expected =
        """def f =
          |  for {
          |    header    <- fontFile.headerLines
          |    parameter <- header.parameters if parameter.nonEmpty
          |  } {
          |    check(header)
          |    check(parameter)
          |  }
          |""".stripMargin

      val config = withBraces(Construct.For -> BracePolicy.Keep).copy(maxColumn = 80)

      input should formatStablyTo(expected, config)
    }

    "go to the braces form with a comment between its enumerators" in {
      val input =
        """def f =
          |  for (h <- headers; // the font headers
          |       p <- h.params) {
          |    check(h)
          |    check(p)
          |  }
          |""".stripMargin

      val expected =
        """def f =
          |  for {
          |    h <- headers // the font headers
          |    p <- h.params
          |  } {
          |    check(h)
          |    check(p)
          |  }
          |""".stripMargin

      input should formatStablyTo(expected, withBraces(Construct.For -> BracePolicy.Keep))
    }

    "go to the braces form with an enumerator over several lines" in {
      val input =
        """def f =
          |  for (x <- xs.map { y =>
          |    val z = y
          |    z
          |  }) {
          |    check(x)
          |    check(x)
          |  }
          |""".stripMargin

      val expected =
        """def f =
          |  for {
          |    x <- xs.map { y =>
          |           val z = y
          |           z
          |         }
          |  } {
          |    check(x)
          |    check(x)
          |  }
          |""".stripMargin

      input should formatStablyTo(expected, withBraces(Construct.For -> BracePolicy.Keep))
    }

  }

  "a multiline for loop written with braces" should {

    "keep its braces with braces.for = keep, even when its enumerators fit on one line" in {
      val input =
        """def f =
          |  for {
          |    h <- headers
          |    p <- h.params
          |  } {
          |    check(h)
          |    check(p)
          |  }
          |""".stripMargin

      val expected = input

      input should formatStablyTo(expected, withBraces(Construct.For -> BracePolicy.Keep))
    }

    "keep its braces with braces.for = force-braces" in {
      val input =
        """def f =
          |  for {
          |    h <- headers
          |    p <- h.params
          |  } {
          |    check(h)
          |    check(p)
          |  }
          |""".stripMargin

      val expected = input

      input should formatStablyTo(expected, withBraces(Construct.For -> BracePolicy.ForceBraces))
    }

  }

  "a multiline braceless for loop" should {

    "stay braceless with braces.for = keep" in {
      val input =
        """def f =
          |  for (h, f) <- tests do
          |    check(h)
          |    check(f)
          |""".stripMargin

      val expected = input

      input should formatStablyTo(expected, withBraces(Construct.For -> BracePolicy.Keep))
    }

    "get braces with braces.for = force-braces, even when its enumerators fit on one line" in {
      val input =
        """def f =
          |  for
          |    h <- headers
          |    p <- h.params
          |  do
          |    check(h)
          |    check(p)
          |""".stripMargin

      val expected =
        """def f =
          |  for {
          |    h <- headers
          |    p <- h.params
          |  } {
          |    check(h)
          |    check(p)
          |  }
          |""".stripMargin

      input should formatStablyTo(expected, withBraces(Construct.For -> BracePolicy.ForceBraces))
    }

    "get braces with braces.for = force-braces when its enumerators do not fit on one line" in {
      val input =
        """def f =
          |  for
          |    header    <- fontFile.headerLines
          |    parameter <- header.parameters if parameter.nonEmpty
          |  do
          |    check(header)
          |    check(parameter)
          |""".stripMargin

      val expected =
        """def f =
          |  for {
          |    header    <- fontFile.headerLines
          |    parameter <- header.parameters if parameter.nonEmpty
          |  } {
          |    check(header)
          |    check(parameter)
          |  }
          |""".stripMargin

      val config = withBraces(Construct.For -> BracePolicy.ForceBraces).copy(maxColumn = 80)

      input should formatStablyTo(expected, config)
    }

  }

  "a multiline for-yield in parentheses with other brace styles" should {

    "stay as written" in {
      val input =
        """def f =
          |  for (a <- xs;
          |        b <- ys) yield a + b
          |""".stripMargin

      val expected = input

      val configs =
        List(
          withBraces(Construct.ForYield -> BracePolicy.Keep),
          withBraces(Construct.ForYield -> BracePolicy.ForceBraces),
          Config.default.copy(compat213 = true),
        )

      configs.foreach(config => input should formatTo(expected, config))
    }

  }

}
