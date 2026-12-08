package com.colofabrix.scala.dixtra.cli

import cats.data.ValidatedNel
import cats.effect.{ ExitCode, IO }
import cats.effect.unsafe.implicits.global
import com.colofabrix.scala.dixtra.Main
import com.colofabrix.scala.dixtra.cli.config.{ ConfigCli, LoadedConfig }
import java.nio.file.{ Files, Path }
import scala.collection.mutable.ListBuffer
import org.scalatest.matchers.should.Matchers
import org.scalatest.wordspec.AnyWordSpec

/**
 * `dixtra validate`: every configuration under the paths, and the one formatting each path would use, is checked, every
 * problem of every one is reported, and the run fails at the end when any configuration has a problem. No source file
 * is read or written.
 */
class ValidationSpec extends AnyWordSpec with Matchers {

  private def directory(): Path =
    Files.createTempDirectory("dixtra-validation")

  private def write(root: Path, relative: String, content: String): Path =
    val file = root.resolve(relative)
    Files.createDirectories(file.getParent)
    Files.writeString(file, content)

  private def validate(options: ValidateOptions): (ExitCode, List[String], List[String]) =
    val outLines = ListBuffer.empty[String]
    val errLines = ListBuffer.empty[String]
    val printer  = CliReport.Printer(line => IO(outLines += line).void, line => IO(errLines += line).void)
    val code     = Main.program(CliCommand.Validate(options), printer, None).unsafeRunSync()
    (code, outLines.toList, errLines.toList)

  private def options(paths: List[Path], config: Option[ValidatedNel[String, LoadedConfig]] = None): ValidateOptions =
    ValidateOptions(paths, config)

  "the validation of the configurations under a path" should {

    "report every configuration under it as valid, leaving the sources alone" in {
      val root   = directory()
      val source = write(root, "src/Main.scala", "object Main {\n  val x    = 1\n}\n")
      val _      = write(root, ".dixtra.conf", "config-version = 1.0.0\n")
      val _      = write(root, "module/.dixtra.conf", "config-version = 1.0.0\nmax-column = 100\n")

      val (code, outLines, errLines) = validate(options(List(root)))
      val actual                     = (code, outLines, errLines, Files.readString(source))
      val expected =
        (
          ExitCode.Success,
          List("2 configs: 2 valid, 0 invalid"),
          List.empty[String],
          "object Main {\n  val x    = 1\n}\n",
        )

      actual shouldBe expected
    }

    "accumulate the problems of every configuration and fail at the end" in {
      val root = directory()
      val _    = write(root, "one/.dixtra.conf", "max-colum = 900\n")
      val _    = write(root, "two/.dixtra.conf", "{{{\n")

      val (code, outLines, errLines) = validate(options(List(root)))
      val actual =
        (
          code,
          outLines,
          errLines.count(_.startsWith("error: ")),
          errLines.count(_.startsWith("warning: ")),
          errLines.exists(_.contains("one")) && errLines.exists(_.contains("two")),
        )
      val expected = (ExitCode(2), List("2 configs: 0 valid, 2 invalid"), 1, 1, true)

      actual shouldBe expected
    }

    "fail on a path that is neither a directory nor a file" in {
      val missing = directory().resolve("absent")

      val actual = validate(options(List(missing)))
      val expected =
        (
          ExitCode(2),
          List("1 config: 0 valid, 1 invalid"),
          List(s"error: ${missing.toString}: no such file or directory"),
        )

      actual shouldBe expected
    }

    "validate the configuration above a path, which formatting it would use, once" in {
      val root   = directory()
      val module = root.resolve("module")
      val conf   = write(root, ".dixtra.conf", "{{{\n")
      val _      = write(root, "module/src/.dixtra.conf", "config-version = 1.0.0\n")

      val (code, outLines, errLines) = validate(options(List(module, module.resolve("src"), conf)))
      val actual =
        (
          code,
          outLines,
          errLines.size,
          errLines.forall(_.startsWith(s"error: ${conf.toAbsolutePath.normalize.toString}")),
        )
      val expected = (ExitCode(2), List("2 configs: 1 valid, 1 invalid"), 1, true)

      actual shouldBe expected
    }

    "skip the configurations inside a target directory" in {
      val root   = directory()
      val unused = write(root, "module/target/.dixtra.conf", "{{{\n")

      val (code, outLines, errLines) = validate(options(List(root)))
      val actual                     = (code, outLines, errLines, Files.exists(unused))
      val expected                   = (ExitCode.Success, List.empty[String], List.empty[String], true)

      actual shouldBe expected
    }

    "validate the configuration given on the command line instead of the ones under the paths" in {
      val root          = directory()
      val _             = write(root, ".dixtra.conf", "{{{\n")
      val commandConfig = ConfigCli.load("max-colum = 900\n", root)

      val (code, outLines, errLines) = validate(options(List(root), Some(commandConfig)))
      val actual                     = (code, outLines, errLines.exists(_.contains("unknown setting")))
      val expected                   = (ExitCode(2), List("1 config: 0 valid, 1 invalid"), true)

      actual shouldBe expected
    }

  }

}
