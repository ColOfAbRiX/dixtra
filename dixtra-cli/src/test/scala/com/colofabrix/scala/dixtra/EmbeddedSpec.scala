package com.colofabrix.scala.dixtra

import com.colofabrix.scala.dixtra.cli.config.ConfigCli
import com.colofabrix.scala.dixtra.testkit.TempFiles.*
import java.nio.file.{ Path, Paths }
import java.util.function.Consumer
import org.scalatest.matchers.should.Matchers
import org.scalatest.wordspec.AnyWordSpec
import scala.collection.mutable.ListBuffer
import scala.jdk.CollectionConverters.*

/**
 * The command line run inside another JVM (the sbt plugin), and `--changed-since`.
 */
class EmbeddedSpec extends AnyWordSpec with Matchers {

  private val unformatted =
    "val x =\n  list.filter(_ > 0).map(_ * 2).headOption\n"

  // The exit code and the lines given to `out` and `err`.
  private def run(args: String*): (Int, List[String], List[String]) =
    val out = ListBuffer.empty[String]
    val err = ListBuffer.empty[String]

    val code =
      Embedded.run(args.toArray, (line => out += line): Consumer[String], (line => err += line): Consumer[String])

    (code, out.toList, err.toList)

  private def git(dir: Path, args: String*): Unit =
    val command = List("git", "-c", "user.name=test", "-c", "user.email=test@example.com") ++ args

    val process =
      new ProcessBuilder(command.asJava)
        .directory(dir.toFile)
        .redirectErrorStream(true)
        .start()

    val _ = process.getInputStream.readAllBytes()
    val _ = process.waitFor() shouldBe 0

  "the embedded command line" should {

    "report each file and return the exit code without exiting" in {
      withTempDir { dir =>
        val file = write(dir.resolve("A.scala"), unformatted)
        val expected = (1, List(s"would format: ${file.toString}", "1 file: 1 would format"), Nil)
        val actual = run("check", file.toString)

        actual shouldBe expected
      }
    }

    "return 2 when a file cannot be formatted" in {
      withTempDir { dir =>
        val file = write(dir.resolve("Broken.scala"), "object Broken {\n")

        val expected = (2, List("1 file: 1 failed"), true)

        val (code, out, err) = run("check", file.toString)
        val actual           = (code, out, err.exists(_.startsWith(s"failed: ${file.toString}")))

        actual shouldBe expected
      }
    }

    "return 2 for an invalid --config-override, failing the file without writing it" in {
      withTempDir { dir =>
        val file = write(dir.resolve("A.scala"), unformatted)

        val expected = (2, List("1 file: 1 failed"), 1, unformatted)

        val (code, out, err) = run("format", "--config-override", "max-column = wide", file.toString)
        val actual           = (code, out, err.count(_.startsWith(s"failed: ${file.toString}")), read(file))

        actual shouldBe expected
      }
    }

    "return 0 and the usage for --help" in {
      val expected = (0, Nil, true)

      val (code, out, err) = run("--help")
      val actual           = (code, out, err.exists(_.contains("validate")))

      actual shouldBe expected
    }

    "return 1 and the usage for invalid arguments" in {
      val expected = (1, Nil, true)

      val (code, out, err) = run("format", "--max-column", "0", "A.scala")
      val actual           = (code, out, err.exists(_.contains("--max-column must be a positive integer")))

      actual shouldBe expected
    }

  }

  "a .dixtra.conf" should {

    "print a warning for each unknown key, once, and format with the known settings" in {
      withTempDir { dir =>
        val conf = write(dir.resolve(ConfigCli.fileName), "max-colum = 30\n")
        val a    = write(dir.resolve("A.scala"), unformatted)
        val b    = write(dir.resolve("B.scala"), unformatted)

        val expected =
          (
            1,
            List(s"would format: ${a.toString}", s"would format: ${b.toString}", "2 files: 2 would format"),
            List(s"warning: ${conf.toString}: unknown setting max-colum (line 1), ignored"),
          )

        val actual = run("check", a.toString, b.toString)

        actual shouldBe expected
      }
    }

    "format the files its path-overrides match with their settings" in {
      withTempDir { dir =>
        val call = "def f =\n  compute(\n    firstArgument,\n    secondArgument,\n  )\n"
        val _ =
          write(dir.resolve(ConfigCli.fileName), """path-overrides { "legacy/**" { trailing-commas = never } }""")
        val old = write(dir.resolve("legacy").resolve("A.scala"), call)
        val src = write(dir.resolve("src").resolve("A.scala"), call)
        val _   = run("format", "--max-column", "30", dir.toString)

        val expected = (call.replace("secondArgument,", "secondArgument"), call)

        val actual = (read(old), read(src))

        actual shouldBe expected
      }
    }

  }

  "path-overrides that disagree" should {

    "format with the more specific one, without a warning" in {
      withTempDir { dir =>
        val call = "def f =\n  compute(\n    firstArgument,\n    secondArgument,\n  )\n"
        
        val settings =
          """path-overrides {
            |  "**" { call-site.trailing-commas = always }
            |  "legacy/**" { call-site.trailing-commas = never }
            |}""".stripMargin

        val _ = write(dir.resolve(ConfigCli.fileName), settings)
        val a = write(dir.resolve("legacy").resolve("A.scala"), call)
        val b = write(dir.resolve("legacy").resolve("B.scala"), call)

        val expected =
          (
            List.empty[String],
            call.replace("secondArgument,", "secondArgument"),
            call.replace("secondArgument,", "secondArgument"),
          )

        val (_, _, err) = run("format", "--max-column", "30", dir.toString)
        val actual      = (err, read(a), read(b))

        actual shouldBe expected
      }
    }

  }

  "the configuration of each file" should {

    "be the nearest .dixtra.conf, also in a subdirectory of a directory given" in {
      withTempDir { dir =>
        val call = "def f =\n  compute(\n    firstArgument,\n    secondArgument,\n  )\n"
        val _    = write(dir.resolve(ConfigCli.fileName), "max-column = 30\n")
        val _ =
          write(dir.resolve("legacy").resolve(ConfigCli.fileName), "max-column = 30\ntrailing-commas = never\n")
        val old = write(dir.resolve("legacy").resolve("A.scala"), call)
        val src = write(dir.resolve("src").resolve("A.scala"), call)
        val _   = run("format", dir.toString)

        val expected = (call.replace("secondArgument,", "secondArgument"), call)

        val actual = (read(old), read(src))

        actual shouldBe expected
      }
    }

    "take --config-override over the discovered configuration" in {
      withTempDir { dir =>
        val call = "def f =\n  compute(\n    firstArgument,\n    secondArgument,\n  )\n"
        val _    = write(dir.resolve(ConfigCli.fileName), "max-column = 30\n")
        val src  = write(dir.resolve("A.scala"), call)
        val _    = run("format", "--config-override", "trailing-commas = never", dir.toString)

        val expected = call.replace("secondArgument,", "secondArgument")

        val actual = read(src)

        actual shouldBe expected
      }
    }

    "exclude a file given explicitly that its paths exclude" in {
      withTempDir { dir =>
        val _    = write(dir.resolve(ConfigCli.fileName), "paths.excluded = [\"generated/**\"]\n")
        val file = write(dir.resolve("generated").resolve("A.scala"), unformatted)

        val expected = (0, List("0 files"), unformatted)

        val (code, out, _) = run("format", file.toString)
        val actual         = (code, out, read(file))

        actual shouldBe expected
      }
    }

    "select the files by the paths of a --config-path outside the project, from the working directory" in {
      withTempDirIn(Paths.get("target")) { dir =>
        withTempDir { confDir =>
          val project =
            Paths
              .get("")
              .toAbsolutePath
              .relativize(dir.toAbsolutePath)
              .toString
              .replace('\\', '/')

          val conf = write(confDir.resolve("custom.conf"), s"""paths.excluded = ["$project/generated"]\n""")
          val src  = write(dir.resolve("src").resolve("A.scala"), unformatted)
          val gen  = write(dir.resolve("generated").resolve("G.scala"), unformatted)

          val shown =
            Paths
              .get("")
              .toAbsolutePath
              .relativize(src.toAbsolutePath)

          val expected = (1, List(s"would format: ${shown.toString}", "1 file: 1 would format"), unformatted)

          val (code, out, _) = run("check", "--config-path", conf.toString, dir.toString)
          val actual         = (code, out, read(gen))

          actual shouldBe expected
        }
      }
    }

    "select the files by the paths of --config-override from the directory of the .dixtra.conf" in {
      withTempDir { dir =>
        val _   = write(dir.resolve(ConfigCli.fileName), "max-column = 100\n")
        val src = write(dir.resolve("src").resolve("A.scala"), unformatted)
        val _   = write(dir.resolve("generated").resolve("G.scala"), unformatted)

        val expected = (1, List(s"would format: ${src.toString}", "1 file: 1 would format"))

        val (code, out, _) = run("check", "--config-override", """paths.excluded = ["generated"]""", dir.toString)
        val actual         = (code, out)

        actual shouldBe expected
      }
    }

  }

  "the report" should {

    "list the files in the order they were found, whatever their configuration" in {
      withTempDir { dir =>
        val _ = write(dir.resolve("b").resolve(ConfigCli.fileName), "max-column = 100\n")
        val a = write(dir.resolve("a").resolve("A.scala"), unformatted)
        val b = write(dir.resolve("b").resolve("B.scala"), unformatted)
        val c = write(dir.resolve("c").resolve("C.scala"), unformatted)

        val expected =
          (
            1,
            List(
              s"would format: ${a.toString}",
              s"would format: ${b.toString}",
              s"would format: ${c.toString}",
              "3 files: 3 would format",
            ),
          )

        val (code, out, _) = run("check", dir.toString)
        val actual         = (code, out)

        actual shouldBe expected
      }
    }

  }

  "--changed-since" should {

    "process only the files changed since the ref, untracked ones included" in {
      withTempDir { dir =>
        git(dir, "init", "-q")
        val committed = write(dir.resolve("A.scala"), unformatted)
        git(dir, "add", "A.scala")
        git(dir, "commit", "-q", "-m", "a")
        val untracked      = write(dir.resolve("B.scala"), unformatted)
        val (code, out, _) = run("check", "--changed-since", "HEAD", dir.toString)
        val report         = out.map(_.replace(untracked.toString, "B"))
        val listsCommitted = out.exists(_.contains(committed.getFileName.toString))

        val expected = (1, List("would format: B", "1 file: 1 would format"), false)

        val actual = (code, report, listsCommitted)

        actual shouldBe expected
      }
    }

    "not fail on an invalid nested configuration none of whose files changed" in {
      withTempDir { dir =>
        git(dir, "init", "-q")
        val _ = write(dir.resolve("old").resolve(ConfigCli.fileName), "max-column = wide\n")
        val _ = write(dir.resolve("old").resolve("A.scala"), unformatted)
        git(dir, "add", ".")
        git(dir, "commit", "-q", "-m", "a")
        val file = write(dir.resolve("B.scala"), unformatted)

        val expected = (1, List(s"would format: ${file.toString}", "1 file: 1 would format"))

        val (code, out, _) = run("check", "--changed-since", "HEAD", dir.toString)
        val actual         = (code, out)

        actual shouldBe expected
      }
    }

    "fail on an invalid nested configuration one of whose files changed" in {
      withTempDir { dir =>
        git(dir, "init", "-q")
        val _ = write(dir.resolve("old").resolve(ConfigCli.fileName), "max-column = wide\n")
        git(dir, "add", ".")
        git(dir, "commit", "-q", "-m", "a")
        val file = write(dir.resolve("old").resolve("A.scala"), unformatted)

        val expected = (2, true)

        val (code, _, err) = run("check", "--changed-since", "HEAD", dir.toString)
        val actual         = (code, err.exists(_.startsWith(s"failed: ${file.toString}")))

        actual shouldBe expected
      }
    }

    "fail outside a git repository" in {
      withTempDir { dir =>
        val expected = (2, true)

        val (code, _, err) = run("format", "--changed-since", "HEAD", dir.toString)
        val actual         = (code, err.exists(_.startsWith(s"failed: ${dir.toString}")))

        actual shouldBe expected
      }
    }

  }

}
