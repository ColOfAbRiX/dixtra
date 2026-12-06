package com.colofabrix.scala.dixtra.cli.config

import cats.data.*
import cats.effect.unsafe.implicits.global
import com.colofabrix.scala.dixtra.*
import com.colofabrix.scala.dixtra.testkit.TempFiles.*
import java.nio.file.Path
import org.scalatest.matchers.should.Matchers
import org.scalatest.wordspec.AnyWordSpec

/**
 * The configuration of each formatted file: the nearest `.dixtra.conf`, or `--config-path`, with `--config-override`
 * over either.
 */
class ConfigResolverSpec extends AnyWordSpec with Matchers {

  // The configuration of each file of `files`, as the resolver gives it
  private def configs(
    files: List[Path],
    configPath: Option[ValidatedNel[String, LoadedConfig]] = None,
    configOverride: Option[ValidatedNel[String, LoadedConfig]] = None,
  ): List[ValidatedNel[String, Config]] =
    val configOf = ConfigResolver.resolve(files, configPath, configOverride).unsafeRunSync()
    files.map(file => configOf(file).andThen(_.configFor(file)))

  private def expectedConfig(settings: String): ValidatedNel[String, Config] =
    ConfigCli.fromString(settings)

  "the resolver" should {

    "give each file the nearest .dixtra.conf, also in a subdirectory" in {
      withTempDir { dir =>
        val _     = write(dir.resolve(ConfigCli.fileName), "max-column = 100\n")
        val _     = write(dir.resolve("sub").resolve(ConfigCli.fileName), "max-column = 30\n")
        val root  = write(dir.resolve("A.scala"), "")
        val deep  = write(dir.resolve("sub").resolve("deep").resolve("B.scala"), "")
        val other = write(dir.resolve("other").resolve("C.scala"), "")

        val expected =
          List(
            expectedConfig("max-column = 100"),
            expectedConfig("max-column = 30"),
            expectedConfig("max-column = 100"),
          )

        val actual = configs(List(root, deep, other))

        actual shouldBe expected
      }
    }

    "give every file the configuration of --config-path" in {
      withTempDir { dir =>
        val _          = write(dir.resolve("sub").resolve(ConfigCli.fileName), "max-column = 30\n")
        val file       = write(dir.resolve("sub").resolve("A.scala"), "")
        val configPath = ConfigCli.load("max-column = 50", dir)

        val expected = List(expectedConfig("max-column = 50"))

        val actual = configs(List(file), configPath = Some(configPath))

        actual shouldBe expected
      }
    }

    "layer --config-override over the discovered configuration" in {
      withTempDir { dir =>
        val _              = write(dir.resolve(ConfigCli.fileName), "max-column = 100\ntrailing-commas = never\n")
        val file           = write(dir.resolve("A.scala"), "")
        val configOverride = ConfigCli.load("max-column = 80", dir)

        val expected = List(expectedConfig("max-column = 80, trailing-commas = never"))

        val actual = configs(List(file), configOverride = Some(configOverride))

        actual shouldBe expected
      }
    }

    "let --config-override beat the path-overrides of the discovered configuration" in {
      withTempDir { dir =>
        val settings       = """path-overrides { "legacy/**" { max-column = 50, trailing-commas = never } }"""
        val _              = write(dir.resolve(ConfigCli.fileName), settings)
        val file           = write(dir.resolve("legacy").resolve("A.scala"), "")
        val configOverride = ConfigCli.load("max-column = 80", dir)

        val expected = List(expectedConfig("max-column = 80, trailing-commas = never"))

        val actual = configs(List(file), configOverride = Some(configOverride))

        actual shouldBe expected
      }
    }

    "name --config-override in its errors" in {
      withTempDir { dir =>
        val file           = write(dir.resolve("A.scala"), "")
        val configOverride = ConfigCli.load("{{{", dir)

        val expected = List(true)

        val actual =
          configs(List(file), configOverride = Some(configOverride))
            .map(_.fold(_.forall(_.startsWith("--config-override: ")), _ => false))

        actual shouldBe expected
      }
    }

  }

}
