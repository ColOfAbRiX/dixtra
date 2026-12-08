package com.colofabrix.scala.dixtra.cli

import cats.effect.ExitCode

/**
 * The exit codes of the dixtra CLI, which the sbt plugin and scripts branch on. An invalid command line exits with 1,
 * after its usage (see declinio).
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
   * A failure: a file could not be parsed or formatted, or a configuration is invalid.
   */
  val failure: ExitCode = ExitCode(2)

}
