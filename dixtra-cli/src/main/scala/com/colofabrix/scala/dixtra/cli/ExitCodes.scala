package com.colofabrix.scala.dixtra.cli

import cats.effect.ExitCode

/**
 * The exit codes of the dixtra CLI, which the sbt plugin and scripts branch on.
 */
object ExitCodes {

  /**
   * Everything went well: the files are formatted, or the configurations valid.
   */
  val success: ExitCode = ExitCode(0)

  /**
   * `dixtra check` found files that would be reformatted.
   */
  val unformatted: ExitCode = ExitCode(1)

  /**
   * The command line or its options are invalid.
   */
  val usage: ExitCode = ExitCode(2)

  /**
   * A failure: a file could not be parsed or formatted, or a configuration is invalid.
   */
  val failure: ExitCode = ExitCode(3)

}
