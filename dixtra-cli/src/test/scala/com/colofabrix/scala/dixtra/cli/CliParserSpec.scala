package com.colofabrix.scala.dixtra.cli

import com.monovore.decline.*
import java.nio.file.Paths
import org.scalatest.matchers.should.Matchers
import org.scalatest.wordspec.AnyWordSpec

/**
 * Subcommand and option parsing and validation of the CLI arguments.
 */
class CliParserSpec extends AnyWordSpec with Matchers {

  private def parse(args: String*): Either[Help, CliCommand] =
    Command("dixtra", "")(CliParser.options).parse(args.toList)

  private def errorsOf(args: String*): List[String] =
    parse(args*)
      .left
      .toOption
      .toList
      .flatMap(_.errors)

  private val defaults: FormatOptions =
    FormatOptions(
      List(Paths.get("A.scala")),
      configPath = None,
      configOverride = None,
      maxColumn = None,
      changedSince = None,
      quiet = false,
    )

  "the CLI parser" should {

    "parse format with the default options" in {
      val expected = Right(CliCommand.Format(defaults))
      val actual   = parse("format", "A.scala")
      actual shouldBe expected
    }

    "parse check with a positive max column, a git ref and the quiet flag" in {
      val expected =
        Right(CliCommand.Check(defaults.copy(maxColumn = Some(100), changedSince = Some("main"), quiet = true)))
      val actual = parse("check", "--max-column", "100", "--changed-since", "main", "-q", "A.scala")
      actual shouldBe expected
    }

    "parse validate with its paths" in {
      val expected = Right(CliCommand.Validate(ValidateOptions(List(Paths.get("."), Paths.get("sub")), None)))
      val actual   = parse("validate", ".", "sub")
      actual shouldBe expected
    }

    "accept an invalid override, leaving its errors to the run" in {
      val expected = Right(true)
      val actual =
        parse("format", "--config-override", "max-column = wide", "A.scala").map {
          case CliCommand.Format(options) => options.configOverride.exists(_.isInvalid)
          case _                          => false
        }
      actual shouldBe expected
    }

    "reject a command line without a subcommand" in {
      val expected = true
      val actual   = errorsOf("A.scala").nonEmpty
      actual shouldBe expected
    }

    "reject the removed flags after a subcommand" in {
      val table =
        List(
          List("format", "--check", "A.scala"),
          List("format", "-c", "A.scala"),
          List("format", "--validate", "A.scala"),
          List("check", "--validate", "A.scala"),
          List("format", "--config-string", "max-column = 80", "A.scala"),
        )

      table.foreach { args =>
        val expected = true
        val actual   = errorsOf(args*).nonEmpty
        actual shouldBe expected
      }
    }

    "reject the formatting options in validate" in {
      val table =
        List(
          List("validate", "--max-column", "80", "."),
          List("validate", "--changed-since", "HEAD", "."),
          List("validate", "--quiet", "."),
          List("validate", "--config-override", "max-column = 80", "."),
        )

      table.foreach { args =>
        val expected = true
        val actual   = errorsOf(args*).nonEmpty
        actual shouldBe expected
      }
    }

    "reject --config-override together with --config-path" in {
      val expected =
        List(
          "--config-override cannot be used with --config-path: write the overriding settings in the configuration file",
        )
      val actual = errorsOf("format", "--config-override", "max-column = 80", "--config-path", "x.conf", "A.scala")
      actual shouldBe expected
    }

    "reject a max column that is not positive, given with the long or the short flag" in {
      val table = List(List("--max-column", "0") -> "0", List("-w", "-3") -> "-3")

      table.foreach { (flags, value) =>
        val expected = List(s"--max-column must be a positive integer, got $value")
        val actual   = errorsOf((("format" :: flags) :+ "A.scala")*)
        actual shouldBe expected
      }
    }

  }

}
