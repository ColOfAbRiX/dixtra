package com.colofabrix.scala.dixtra

import cats.effect.ExitCode
import cats.effect.unsafe.implicits.global
import org.scalatest.matchers.should.Matchers
import org.scalatest.wordspec.AnyWordSpec

/**
 * Smoke tests for the CLI entry point wiring.
 */
class MainSpec extends AnyWordSpec with Matchers {

  "Main.run" should {

    "exit with the usage code when no subcommand is supplied" in {
      val expected = ExitCode(2)
      val actual   = Main.run(List.empty).unsafeRunSync()
      actual shouldBe expected
    }

    "exit with the usage code when a subcommand has no paths" in {
      val expected = ExitCode(2)
      val actual   = Main.run(List("format")).unsafeRunSync()
      actual shouldBe expected
    }

    "print the version and succeed with --version" in {
      val expected = ExitCode.Success
      val actual   = Main.run(List("--version")).unsafeRunSync()
      actual shouldBe expected
    }

    "print the usage and succeed with --help" in {
      val expected = ExitCode.Success
      val actual   = Main.run(List("--help")).unsafeRunSync()
      actual shouldBe expected
    }

    "exit with the usage code when --max-column is not positive" in {
      val expected = ExitCode(2)
      val actual   = Main.run(List("format", "--max-column", "0", "x.scala")).unsafeRunSync()
      actual shouldBe expected
    }

  }

}
