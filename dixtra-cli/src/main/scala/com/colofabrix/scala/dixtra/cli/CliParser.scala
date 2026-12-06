package com.colofabrix.scala.dixtra.cli

import cats.data.NonEmptyList
import cats.syntax.all.*
import com.colofabrix.scala.dixtra.cli.config.ConfigCli
import com.monovore.decline.*
import java.nio.file.Path

/**
 * Decline definitions of the dixtra CLI: the subcommands `format`, `check` and `validate`, and `--version`.
 *
 * `format` and `check` take one or more file or directory paths, an optional configuration file or overriding settings
 * (see [[com.colofabrix.scala.dixtra.cli.config.ConfigCli]]), an optional `--max-column` width (which must be a
 * positive integer) overriding the configured one, a `--changed-since` git ref that limits them to the files changed
 * since then, and a `--quiet` flag that leaves the unchanged files out of the report. `validate` takes the paths and an
 * optional configuration file only.
 */
object CliParser {

  /**
   * The name of the command line.
   */
  val name: String =
    "dixtra"

  /**
   * The description of the command line.
   */
  val header: String =
    "Opinionated formatter for Scala 3."

  private val paths: Opts[List[Path]] =
    Opts
      .arguments[Path]("path")
      .map((arguments: NonEmptyList[Path]) => arguments.toList)

  private val maxColumn: Opts[Option[Int]] =
    Opts
      .option[Int]("max-column", "Maximum line width before a construct breaks.", "w")
      .mapValidated { width =>
        if width > 0 then width.validNel
        else s"--max-column must be a positive integer, got ${width.toString}".invalidNel
      }
      .orNone

  private val changedSince: Opts[Option[String]] =
    Opts
      .option[String](
        "changed-since",
        "Only the files changed since a git ref: committed since, uncommitted or untracked " +
        "(HEAD: only the uncommitted ones).",
        metavar = "ref",
      )
      .orNone

  private val quiet: Opts[Boolean] =
    Opts
      .flag("quiet", "List only the files that change or fail, not the unchanged ones.", "q")
      .orFalse

  private val formatOptions: Opts[FormatOptions] =
    (paths, ConfigCli.declineOpts, maxColumn, changedSince, quiet).mapN {
      case (files, (configPath, configOverride), width, ref, isQuiet) =>
        FormatOptions(files, configPath, configOverride, width, ref, isQuiet)
    }

  private val validateOptions: Opts[ValidateOptions] =
    (paths, ConfigCli.configPathOpts).mapN(ValidateOptions.apply)

  private val format: Command[CliCommand] =
    Command("format", "Format the files in place.")(formatOptions.map(CliCommand.Format.apply))

  private val check: Command[CliCommand] =
    Command("check", "Report the files that are not formatted, without writing them.")(
      formatOptions.map(CliCommand.Check.apply),
    )

  private val validate: Command[CliCommand] =
    Command(
      "validate",
      "Validate the configurations of the paths without formatting anything, reporting every problem.")(
      validateOptions.map(CliCommand.Validate.apply),
    )

  private val version: Opts[CliCommand] =
    Opts
      .flag("version", "Print the version number and exit.", "v")
      .as(CliCommand.Version)

  /**
   * The combined CLI options: a subcommand, or `--version`.
   */
  val options: Opts[CliCommand] =
    version orElse Opts.subcommands(format, check, validate)

  /**
   * The command line.
   */
  val command: Command[CliCommand] =
    Command(name, header)(options)

  /**
   * The command of `args`, or the usage to print: with errors for invalid arguments, without for `--help`.
   */
  def parse(args: List[String]): Either[Help, CliCommand] =
    command.parse(args)

}
