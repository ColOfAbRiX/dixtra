package com.colofabrix.scala.dixtra.cli.files

import cats.effect.unsafe.implicits.global
import com.colofabrix.scala.dixtra.model.PathsConfig
import com.colofabrix.scala.dixtra.testkit.TempFiles.*
import java.nio.file.*
import org.scalatest.matchers.should.Matchers
import org.scalatest.wordspec.AnyWordSpec

/**
 * The discovery of the Scala sources of the CLI paths, and their selection by the `paths` of a configuration.
 */
class SourceFilesSpec extends AnyWordSpec with Matchers {

  private val workingDirectory =
    Paths
      .get("")
      .toAbsolutePath
      .normalize

  // The path of `dir` relative to the working directory, with `/` between directories.
  private def fromWorkingDirectory(dir: Path): String =
    workingDirectory
      .relativize(dir.toAbsolutePath.normalize)
      .toString
      .replace('\\', '/')

  "the discovery of the sources" should {

    "list the Scala and sbt files of a directory, sorted, without filtering them" in {
      withTempDir { dir =>
        val a = write(dir.resolve("src/A.scala"), "")
        val b = write(dir.resolve("build.sbt"), "")
        val _ = write(dir.resolve("README.md"), "")
        val g = write(dir.resolve("generated/G.scala"), "")

        val expected = List(b, g, a).sorted.map(Right(_))

        val actual = SourceFiles.discover(List(dir)).unsafeRunSync()

        actual shouldBe expected
      }
    }

    "skip the hidden and target directories inside a directory" in {
      withTempDir { dir =>
        val a = write(dir.resolve("src/A.scala"), "")
        val _ = write(dir.resolve(".metals/B.scala"), "")
        val _ = write(dir.resolve("target/C.scala"), "")

        val expected = List(Right(a))

        val actual = SourceFiles.discover(List(dir)).unsafeRunSync()

        actual shouldBe expected
      }
    }

    "take a file given explicitly as it is, whatever its extension" in {
      withTempDir { dir =>
        val a        = write(dir.resolve("A.txt"), "")
        val expected = List(Right(a))
        val actual   = SourceFiles.discover(List(a)).unsafeRunSync()

        actual shouldBe expected
      }
    }

    "keep the order of the paths given" in {
      withTempDir { dir =>
        val b        = write(dir.resolve("b/B.scala"), "")
        val a        = write(dir.resolve("a/A.scala"), "")
        val expected = List(Right(b), Right(a))

        val actual = SourceFiles.discover(List(dir.resolve("b"), a)).unsafeRunSync()

        actual shouldBe expected
      }
    }

  }

  "the selection of a file by paths" should {

    "match the globs from the directory of the configuration" in {
      withTempDir { dir =>
        val select = SourceFiles.selector(PathsConfig(List("src/**"), List("src/gen")), dir)

        val expected = List(true, false, false)

        val actual =
          List(dir.resolve("src/A.scala"), dir.resolve("src/gen/B.scala"), dir.resolve("scripts/C.scala")).map(select)

        actual shouldBe expected
      }
    }

    "exclude a file whose directory matches an exclude glob" in {
      withTempDir { dir =>
        val select = SourceFiles.selector(PathsConfig(List("**"), List("**/generated")), dir)

        val expected = List(false, false, true)

        val actual =
          List(
            dir.resolve("generated/A.scala"),
            dir.resolve("modules/core/generated/deep/B.scala"),
            dir.resolve("modules/core/C.scala"),
          ).map(select)

        actual shouldBe expected
      }
    }

    "match a single star within one directory only" in {
      withTempDir { dir =>
        val select   = SourceFiles.selector(PathsConfig(List("src/*.scala"), Nil), dir)
        val expected = List(true, false)
        val actual   = List(dir.resolve("src/A.scala"), dir.resolve("src/deep/B.scala")).map(select)

        actual shouldBe expected
      }
    }

    "match a relative file from the directory of the configuration" in {
      withTempDirIn(Paths.get("target")) { dir =>
        val select   = SourceFiles.selector(PathsConfig(List("src/**"), Nil), dir)
        val relative = Paths.get(fromWorkingDirectory(dir)).resolve("src/A.scala")
        val expected = true
        val actual   = select(relative)

        actual shouldBe expected
      }
    }

    "match the globs from the working directory for a file outside the directory of the configuration" in {
      withTempDirIn(Paths.get("target")) { dir =>
        withTempDir { confDir =>
          val project  = fromWorkingDirectory(dir)
          val select   = SourceFiles.selector(PathsConfig(List(s"$project/src/**"), Nil), confDir)
          val expected = List(true, false)
          val actual   = List(dir.resolve("src/A.scala"), dir.resolve("scripts/B.scala")).map(select)

          actual shouldBe expected
        }
      }
    }

    "select a file outside both the directory of the configuration and the working directory" in {
      withTempDir { dir =>
        val select   = SourceFiles.selector(PathsConfig(List("src/**"), List("**")), dir.resolve("conf"))
        val expected = true
        val actual   = select(dir.resolve("project/A.scala"))

        actual shouldBe expected
      }
    }

  }

}
