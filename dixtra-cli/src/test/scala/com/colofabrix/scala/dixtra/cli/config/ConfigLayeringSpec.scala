package com.colofabrix.scala.dixtra.cli.config

import cats.syntax.all.*
import com.colofabrix.scala.dixtra.testkit.TempFiles.*
import java.nio.file.Paths
import org.scalatest.matchers.should.Matchers
import org.scalatest.wordspec.AnyWordSpec

/**
 * The configuration of each formatted file: the nearest `.dixtra.conf`, with the settings of `--config-override` over
 * it.
 */
class ConfigLayeringSpec extends AnyWordSpec with Matchers {

  private val anchor = Paths.get("").toAbsolutePath

  "the files grouped by their nearest configuration" should {

    "give each file the nearest .dixtra.conf, also in a subdirectory" in {
      withTempDir { dir =>
        val _     = write(dir.resolve(ConfigCli.fileName), "max-column = 100\n")
        val _     = write(dir.resolve("sub").resolve(ConfigCli.fileName), "max-column = 30\n")
        val root  = write(dir.resolve("A.scala"), "")
        val deep  = write(dir.resolve("sub").resolve("deep").resolve("B.scala"), "")
        val other = write(dir.resolve("other").resolve("C.scala"), "")

        val expected =
          List(
            ConfigCli.fromString("max-column = 100") -> List(root, other),
            ConfigCli.fromString("max-column = 30")  -> List(deep),
          )

        val actual = ConfigCli.byNearest(List(root, deep, other)).map((loaded, files) => loaded.map(_.base) -> files)

        actual shouldBe expected
      }
    }

    "give the defaults to a file without a .dixtra.conf" in {
      withTempDir { dir =>
        val file = write(dir.resolve("A.scala"), "")

        val expected = List(ConfigCli.fromString("") -> List(file))

        val actual = ConfigCli.byNearest(List(file)).map((loaded, files) => loaded.map(_.base) -> files)

        actual shouldBe expected
      }
    }

  }

  "a configuration overridden by --config-override" should {

    "take the settings of the override over its own" in {
      val loaded = ConfigCli.load("max-column = 100\ntrailing-commas = never", anchor)
      val upper  = ConfigCli.load("max-column = 80", anchor)

      val expected = ConfigCli.fromString("max-column = 80, trailing-commas = never")

      val actual =
        (loaded, upper)
          .tupled
          .andThen(_.overriddenBy(_))
          .andThen(_.configFor(anchor.resolve("A.scala")))

      actual shouldBe expected
    }

    "take the settings of the override over its path-overrides" in {
      val settings = """path-overrides { "legacy/**" { max-column = 50, trailing-commas = never } }"""
      val loaded   = ConfigCli.load(settings, anchor)
      val upper    = ConfigCli.load("max-column = 80", anchor)
      val file     = anchor.resolve("legacy").resolve("A.scala")

      val expected = ConfigCli.fromString("max-column = 80, trailing-commas = never")

      val actual =
        (loaded, upper)
          .tupled
          .andThen(_.overriddenBy(_))
          .andThen(_.configFor(file))

      actual shouldBe expected
    }

    "ignore the path-overrides of the override, with a warning" in {
      val loaded = ConfigCli.load("max-column = 100", anchor)
      val upper  = ConfigCli.load("""path-overrides { "legacy/**" { max-column = 50 } }""", anchor)
      val file   = anchor.resolve("legacy").resolve("A.scala")

      val expected =
        (ConfigCli.fromString("max-column = 100"), List("--config-override: path-overrides is ignored")).validNel[String]

      val actual =
        (loaded, upper)
          .tupled
          .andThen(_.overriddenBy(_))
          .map(overridden => (overridden.configFor(file), overridden.warnings))

      actual shouldBe expected
    }

  }

}
