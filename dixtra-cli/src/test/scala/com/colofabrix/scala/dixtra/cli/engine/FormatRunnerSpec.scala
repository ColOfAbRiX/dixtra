package com.colofabrix.scala.dixtra.cli.engine

import cats.effect.unsafe.implicits.global
import com.colofabrix.scala.dixtra.*
import com.colofabrix.scala.dixtra.cli.config.ConfigCli
import com.colofabrix.scala.dixtra.cli.files.FileResult
import com.colofabrix.scala.dixtra.model.*
import com.colofabrix.scala.dixtra.testkit.TempFiles.*
import java.nio.file.*
import org.scalatest.matchers.should.Matchers
import org.scalatest.wordspec.AnyWordSpec
import scala.jdk.CollectionConverters.*

/**
 * File-system behaviour of the CLI runner: single files, multiple files, whole directories, check mode, and Scala 2
 * files.
 */
class FormatRunnerSpec extends AnyWordSpec with Matchers {

  // An author-broken-but-fitting chain that the formatter explodes.
  private val unformatted =
    """val x =
      |  list.filter(_ > 0).map(_ * 2).headOption
      |""".stripMargin

  private val formatted =
    """val x =
      |  list
      |    .filter(_ > 0)
      |    .map(_ * 2)
      |    .headOption
      |""".stripMargin

  private def runner(check: Boolean): FormatRunner =
    FormatRunner(Config.default, check)

  private def ignoring(anchor: Path, patterns: String*): FormatRunner =
    selecting(anchor, List("**"), patterns.toList)

  private def selecting(anchor: Path, include: List[String], exclude: List[String]): FormatRunner =
    val paths = PathsConfig(include, exclude)
    FormatRunner.withFormat(false, (_, source) => Dixtra.format(source, Config.default), paths, anchor)

  // A runner with the paths `include` and `exclude` of a configuration whose globs are relative to `anchor`.
  private def anchoredAt(anchor: Path, include: List[String], exclude: List[String]): FormatRunner =
    val globs    = (patterns: List[String]) => patterns.map(glob => s"\"$glob\"").mkString("[", ", ", "]")
    val settings = s"paths.included = ${globs(include)}, paths.excluded = ${globs(exclude)}"
    ConfigCli
      .load(settings, anchor)
      .fold(
        errors => fail(errors.toList.mkString("; ")),
        loaded => FormatRunner(loaded, None, check = false, ResultCache.disabled),
      )

  // A runner in check mode with the configuration `settings`, written in `dir`.
  private def configured(dir: Path, settings: String): FormatRunner =
    val conf = write(dir.resolve(ConfigCli.fileName), settings)
    ConfigCli
      .loadFile(conf)
      .fold(
        errors => fail(errors.toList.mkString("; ")),
        loaded => FormatRunner(loaded, None, check = true, ResultCache.disabled),
      )

  // Formats normally, but throws on any source mentioning `boom`.
  private def explodingFormat(error: Throwable)(source: String): Either[FormatError, String] =
    if source.contains("boom") then throw error
    else Dixtra.format(source, Config.default)

  // The results, a failure as `failed <file name>`.
  private def described(results: List[FileResult]): List[String] =
    results.map {
      case FileResult.Failed(p, _) => s"failed ${p.getFileName.toString}"
      case other                   => other.toString
    }

  private def listDir(dir: Path): List[String] =
    val stream = Files.list(dir)
    try {
      stream
        .iterator()
        .asScala
        .map(_.getFileName.toString)
        .toList
        .sorted
    } finally {
      stream.close()
    }

  "the runner in format mode" should {

    "rewrite a single unformatted file" in {
      withTempDir { dir =>
        val file     = write(dir.resolve("A.scala"), unformatted)
        val expected = (List(FileResult.Formatted(file)), formatted)
        val actual   = (runner(check = false).run(List(file)).unsafeRunSync(), read(file))

        actual shouldBe expected
      }
    }

    "rewrite an sbt file found in a directory, with its top-level settings" in {
      withTempDir { dir =>
        val file     = write(dir.resolve("build.sbt"), "name := \"demo\"\n\n" + unformatted)
        val expected = (List(FileResult.Formatted(file)), "name := \"demo\"\n\n" + formatted)
        val actual   = (runner(check = false).run(List(dir)).unsafeRunSync(), read(file))

        actual shouldBe expected
      }
    }

    "leave an already-formatted file unchanged" in {
      withTempDir { dir =>
        val file     = write(dir.resolve("A.scala"), formatted)
        val expected = (List(FileResult.Unchanged(file)), formatted)
        val actual   = (runner(check = false).run(List(file)).unsafeRunSync(), read(file))

        actual shouldBe expected
      }
    }

    "format multiple files given individually" in {
      withTempDir { dir =>
        val a = write(dir.resolve("A.scala"), unformatted)
        val b = write(dir.resolve("B.scala"), unformatted)

        val expected =
          (Set(FileResult.Formatted(a), FileResult.Formatted(b)), formatted, formatted)

        val results = runner(check = false).run(List(a, b)).unsafeRunSync()
        val actual  = (results.toSet, read(a), read(b))

        actual shouldBe expected
      }
    }

    "report the files in the order they were given" in {
      withTempDir { dir =>
        // Alternate unformatted and formatted files, given in reverse name order.
        val expected = (1 to 20).toList.reverse.map { number =>
          if number % 2 == 0 then
            FileResult.Unchanged(write(dir.resolve(s"F$number.scala"), formatted))
          else
            FileResult.Formatted(write(dir.resolve(s"F$number.scala"), unformatted))
        }

        val files = expected.map {
          case FileResult.Unchanged(path) => path
          case FileResult.Formatted(path) => path
          case other => fail(other.toString)
        }

        val actual = runner(check = false).run(files).unsafeRunSync()

        actual shouldBe expected
      }
    }

    "recurse into a directory and skip non-Scala files" in {
      withTempDir { dir =>
        val a = write(dir.resolve("A.scala"), unformatted)
        val b = write(dir.resolve("nested/B.scala"), unformatted)
        val _ = write(dir.resolve("notes.txt"), "not scala")

        val expected = List(FileResult.Formatted(a), FileResult.Formatted(b))

        val actual = runner(check = false).run(List(dir)).unsafeRunSync()

        actual shouldBe expected
      }
    }

    "skip hidden and target directories inside a directory" in {
      withTempDir { dir =>
        val a = write(dir.resolve("src/A.scala"), unformatted)
        val _ = write(dir.resolve(".history/src/A_20261001.scala"), unformatted)
        val _ = write(dir.resolve("target/gen/B.scala"), unformatted)

        val expected = List(FileResult.Formatted(a))

        val actual = runner(check = false).run(List(dir)).unsafeRunSync()

        actual shouldBe expected
      }
    }

    "skip the directories matched by an ignore pattern" in {
      withTempDir { dir =>
        val a = write(dir.resolve("src/A.scala"), unformatted)
        val _ = write(dir.resolve("src/generated/B.scala"), unformatted)
        val _ = write(dir.resolve("generated/C.scala"), unformatted)

        val expected = List(FileResult.Formatted(a))

        val actual = ignoring(dir, "**/generated/**").run(List(dir)).unsafeRunSync()

        actual shouldBe expected
      }
    }

    "skip the files matched by an ignore pattern" in {
      withTempDir { dir =>
        val a = write(dir.resolve("src/A.scala"), unformatted)
        val _ = write(dir.resolve("src/BuildInfo.scala"), unformatted)

        val expected = List(FileResult.Formatted(a))

        val actual = ignoring(dir, "src/Build*.scala").run(List(dir)).unsafeRunSync()

        actual shouldBe expected
      }
    }

    "match a single star within one directory only" in {
      withTempDir { dir =>
        val a = write(dir.resolve("src/deep/A.scala"), unformatted)
        val _ = write(dir.resolve("src/B.scala"), unformatted)

        val expected = List(FileResult.Formatted(a))

        val actual = ignoring(dir, "src/*.scala").run(List(dir)).unsafeRunSync()

        actual shouldBe expected
      }
    }

    "format only the files matched by an include pattern" in {
      withTempDir { dir =>
        val a = write(dir.resolve("src/main/A.scala"), unformatted)
        val _ = write(dir.resolve("scripts/B.scala"), unformatted)

        val expected = List(FileResult.Formatted(a))

        val actual = selecting(dir, List("src/**"), Nil).run(List(dir)).unsafeRunSync()

        actual shouldBe expected
      }
    }

    "exclude from the included files" in {
      withTempDir { dir =>
        val a = write(dir.resolve("src/main/A.scala"), unformatted)
        val _ = write(dir.resolve("src/gen/B.scala"), unformatted)

        val expected = List(FileResult.Formatted(a))

        val actual = selecting(dir, List("src/**"), List("src/gen")).run(List(dir)).unsafeRunSync()

        actual shouldBe expected
      }
    }

    "skip a file given explicitly that is excluded, relative to the anchor" in {
      withTempDir { dir =>
        val a        = write(dir.resolve("gen/A.scala"), unformatted)
        val expected = (List.empty[FileResult], unformatted)
        val actual   = (anchoredAt(dir, List("**"), List("gen")).run(List(a)).unsafeRunSync(), read(a))

        actual shouldBe expected
      }
    }

    "skip a file given explicitly that is not included, relative to the anchor" in {
      withTempDir { dir =>
        val a        = write(dir.resolve("gen/A.scala"), unformatted)
        val expected = List.empty[FileResult]
        val actual   = anchoredAt(dir, List("src/**"), Nil).run(List(a)).unsafeRunSync()

        actual shouldBe expected
      }
    }

    "format a file given explicitly that is selected, relative to the anchor" in {
      withTempDir { dir =>
        val a        = write(dir.resolve("src/A.scala"), unformatted)
        val expected = List(FileResult.Formatted(a))
        val actual   = anchoredAt(dir, List("src/**"), List("gen")).run(List(a)).unsafeRunSync()

        actual shouldBe expected
      }
    }

    "format a file given explicitly outside the anchor" in {
      withTempDir { dir =>
        val a        = write(dir.resolve("gen/A.scala"), unformatted)
        val expected = List(FileResult.Formatted(a))
        val actual   = anchoredAt(dir.resolve("other"), List("src/**"), List("**")).run(List(a)).unsafeRunSync()

        actual shouldBe expected
      }
    }

    "report a failure for unparseable input without writing" in {
      withTempDir { dir =>
        val file     = write(dir.resolve("Broken.scala"), "val x = (")
        val expected = (List("failed"), "val x = (")
        val results  = runner(check = false).run(List(file)).unsafeRunSync()

        val outcomes =
          results.map {
            case _: FileResult.Failed => "failed"
            case _                    => "other"
          }

        val actual = (outcomes, read(file))

        actual shouldBe expected
      }
    }

    "report a failure for output not equivalent to the input without writing" in {
      withTempDir { dir =>
        val source =
          """package a {
            |  def f =
            |    val x = 1
            |    x
            |  // dixtra: off
            |  val y = 2
            |  // dixtra: on
            |}
            |""".stripMargin

        val file = write(dir.resolve("A.scala"), source)

        val expected =
          (
            List(FileResult.Failed(file, "Formatted output is not equivalent to the input; file left unchanged")),
            source,
          )

        val results = runner(check = false).run(List(file)).unsafeRunSync()
        val actual  = (results, read(file))

        actual shouldBe expected
      }
    }

  }

  "the runner isolating per-file failures" should {

    "keep processing other files when the formatter throws" in {
      withTempDir { dir =>
        val bad    = write(dir.resolve("A.scala"), "val boom = 1\n")
        val good   = write(dir.resolve("B.scala"), "val y =       1\n")
        val format = explodingFormat(new RuntimeException("kaboom"))

        val expected =
          (List(FileResult.Failed(bad, "kaboom"), FileResult.Formatted(good)), "val boom = 1\n", "val y = 1\n")

        val results =
          FormatRunner
            .withFormat(false, format)
            .run(List(bad, good))
            .unsafeRunSync()
        val actual = (results, read(bad), read(good))

        actual shouldBe expected
      }
    }

    "report a stack overflow in the formatter as a failure" in {
      withTempDir { dir =>
        val bad    = write(dir.resolve("A.scala"), "val boom = 1\n")
        val good   = write(dir.resolve("B.scala"), "val x = 1\n")
        val format = explodingFormat(new StackOverflowError())

        val expected = List("failed A.scala", FileResult.Unchanged(good).toString)

        val results =
          FormatRunner
            .withFormat(false, format)
            .run(List(bad, good))
            .unsafeRunSync()
        val actual = described(results)

        actual shouldBe expected
      }
    }

    "keep processing other files when one path cannot be read" in {
      withTempDir { dir =>
        val missing = dir.resolve("Missing.scala")
        val good    = write(dir.resolve("B.scala"), "val y =        1\n")

        val expected = (List("failed Missing.scala", FileResult.Formatted(good).toString), "val y = 1\n")

        val results = runner(check = false).run(List(missing, good)).unsafeRunSync()
        val actual  = (described(results), read(good))

        actual shouldBe expected
      }
    }

  }

  "the runner writing files" should {

    "Fully replace the content and leave no temporary files behind" in {
      withTempDir { dir =>
        val file = write(dir.resolve("A.scala"), "val y =      1\n")

        val expected = (List(FileResult.Formatted(file)), "val y = 1\n", List("A.scala"))

        val results = runner(check = false).run(List(dir)).unsafeRunSync()
        val actual  = (results, read(file), listDir(dir))

        actual shouldBe expected
      }
    }

  }

  "the runner in check mode" should {

    "report a would-format result without modifying the file" in {
      withTempDir { dir =>
        val file = write(dir.resolve("A.scala"), unformatted)

        val expected = (List(FileResult.WouldFormat(file)), unformatted)

        val results = runner(check = true).run(List(file)).unsafeRunSync()
        val actual  = (results, read(file))

        actual shouldBe expected
      }
    }

    "report unchanged for an already-formatted file" in {
      withTempDir { dir =>
        val file     = write(dir.resolve("A.scala"), formatted)
        val expected = List(FileResult.Unchanged(file))
        val actual   = runner(check = true).run(List(file)).unsafeRunSync()

        actual shouldBe expected
      }
    }

  }

  "the runner with a Scala 2 file" should {

    // Procedure syntax: Scala 2.13, dropped by Scala 3.
    val scala2 = "object A {\n  def f()   { println(1) }\n}\n"

    List(false, true).foreach { check =>
      s"skip it without modifying it (check = ${check.toString})" in {
        withTempDir { dir =>
          val file = write(dir.resolve("A.scala"), scala2)

          val expected = (List(FileResult.Skipped(file, "scala 2")), scala2)

          val results = runner(check).run(List(file)).unsafeRunSync()
          val actual  = (results, read(file))

          actual shouldBe expected
        }
      }
    }

    "skip an sbt 1 build definition" in {
      withTempDir { dir =>
        val file     = write(dir.resolve("build.sbt"), "name := \"demo\"\n\ndef f() { println(1) }\n")
        val expected = List(FileResult.Skipped(file, "scala 2"))
        val actual   = runner(check = false).run(List(file)).unsafeRunSync()

        actual shouldBe expected
      }
    }

  }

  "the runner with a configuration file" should {

    "exclude the same files from the directory of the configuration and from a directory below it" in {
      withTempDir { dir =>
        val settings = """paths.excluded = ["src/main/scala/generated/**"]"""
        val a        = write(dir.resolve("src/main/scala/A.scala"), unformatted)
        val _        = write(dir.resolve("src/main/scala/generated/B.scala"), unformatted)
        val runner   = configured(dir, settings)

        val expected = (List(FileResult.WouldFormat(a)), List(FileResult.WouldFormat(a)))

        val actual =
          (
            runner.run(List(dir)).unsafeRunSync(),
            runner.run(List(dir.resolve("src/main/scala"))).unsafeRunSync(),
          )

        actual shouldBe expected
      }
    }

    "include the same files from the directory of the configuration and from a directory below it" in {
      withTempDir { dir =>
        val settings = """paths.included = ["src/main/**"]"""
        val a        = write(dir.resolve("src/main/scala/A.scala"), unformatted)
        val _        = write(dir.resolve("src/test/scala/B.scala"), unformatted)
        val runner   = configured(dir, settings)

        val expected =
          (List(FileResult.WouldFormat(a)), List(FileResult.WouldFormat(a)), List.empty[FileResult])

        val actual =
          (
            runner.run(List(dir)).unsafeRunSync(),
            runner.run(List(dir.resolve("src"))).unsafeRunSync(),
            runner.run(List(dir.resolve("src/test/scala"))).unsafeRunSync(),
          )

        actual shouldBe expected
      }
    }

    "match the globs from the directory of the configuration in nested directories" in {
      withTempDir { dir =>
        val settings = """paths { included = ["modules/**"], excluded = ["modules/core/src/legacy"] }"""
        val a        = write(dir.resolve("modules/core/src/A.scala"), unformatted)
        val _        = write(dir.resolve("modules/core/src/legacy/B.scala"), unformatted)
        val _        = write(dir.resolve("modules/core/src/legacy/deep/C.scala"), unformatted)
        val runner   = configured(dir, settings)

        val expected = (List(FileResult.WouldFormat(a)), List(FileResult.WouldFormat(a)))

        val actual =
          (
            runner.run(List(dir.resolve("modules"))).unsafeRunSync(),
            runner.run(List(dir.resolve("modules/core/src"))).unsafeRunSync(),
          )

        actual shouldBe expected
      }
    }

    "match the globs from the working directory for the files outside the directory of the configuration" in {
      withTempDirIn(Paths.get("target")) { dir =>
        withTempDir { confDir =>
          val project =
            Paths
              .get("")
              .toAbsolutePath
              .relativize(dir.toAbsolutePath)
              .toString
              .replace('\\', '/')

          val settings = s"""paths.included = ["$project/src/**"]"""
          val a        = write(dir.resolve("src/A.scala"), unformatted)
          val _        = write(dir.resolve("scripts/B.scala"), unformatted)
          val runner   = configured(confDir, settings)

          val expected = List(FileResult.WouldFormat(a))

          val actual = runner.run(List(dir)).unsafeRunSync()

          actual shouldBe expected
        }
      }
    }

    "exclude by the globs from the working directory a file given explicitly outside the directory of the configuration" in {
      withTempDirIn(Paths.get("target")) { dir =>
        withTempDir { confDir =>
          val project =
            Paths
              .get("")
              .toAbsolutePath
              .relativize(dir.toAbsolutePath)
              .toString
              .replace('\\', '/')

          val settings = s"""paths.excluded = ["$project/generated"]"""
          val a        = write(dir.resolve("generated/A.scala"), unformatted)
          val runner   = configured(confDir, settings)

          val expected = List.empty[FileResult]

          val actual = runner.run(List(a)).unsafeRunSync()

          actual shouldBe expected
        }
      }
    }

    "format the files outside both the directory of the configuration and the working directory" in {
      withTempDir { dir =>
        val settings = """paths.included = ["src/**"]"""
        val a        = write(dir.resolve("project/scripts/A.scala"), unformatted)
        val runner   = configured(dir.resolve("conf"), settings)

        val expected = List(FileResult.WouldFormat(a))

        val actual = runner.run(List(dir.resolve("project"))).unsafeRunSync()

        actual shouldBe expected
      }
    }

    "prefer the directory of the configuration to the working directory" in {
      withTempDirIn(Paths.get("target")) { dir =>
        val settings = """paths.included = ["src/**"]"""
        val a        = write(dir.resolve("src/A.scala"), unformatted)
        val _        = write(dir.resolve("scripts/B.scala"), unformatted)
        val runner   = configured(dir, settings)

        val expected = List(FileResult.WouldFormat(a))

        val actual = runner.run(List(dir)).unsafeRunSync()

        actual shouldBe expected
      }
    }

  }

}
