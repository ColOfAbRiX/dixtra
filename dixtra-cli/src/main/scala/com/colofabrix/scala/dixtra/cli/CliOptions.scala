package com.colofabrix.scala.dixtra.cli

import cats.data.ValidatedNel
import com.colofabrix.scala.dixtra.cli.config.LoadedConfig
import java.nio.file.Path

/**
 * A command of the dixtra CLI: one subcommand with its options, or the version.
 */
enum CliCommand {

  /**
   * `dixtra format`: format the files in place.
   */
  case Format(options: FormatOptions)

  /**
   * `dixtra check`: report the files that are not formatted, without writing them.
   */
  case Check(options: FormatOptions)

  /**
   * `dixtra validate`: validate the configurations, formatting nothing.
   */
  case Validate(options: ValidateOptions)

  /**
   * `dixtra --version`: print the version.
   */
  case Version

  /**
   * The paths the command works on.
   */
  def paths: List[Path] =
    this match {
      case Format(options)   => options.paths
      case Check(options)    => options.paths
      case Validate(options) => options.paths
      case Version           => Nil
    }

}

/**
 * The options of `dixtra format` and `dixtra check`.
 *
 * @param paths The files and/or directories to format. Directories are searched recursively for Scala sources.
 * @param configPath The configuration file given with `--config-path`, if any, or the errors that make it invalid;
 *                   otherwise each file uses the nearest `.dixtra.conf` or the defaults.
 * @param configOverride The settings given with `--config-override`, if any, or the errors that make them invalid,
 *                       applied over the configuration of each file.
 * @param maxColumn The maximum line width, overriding the configuration.
 * @param changedSince A git ref: when given, only the files changed since it (see
 *                     [[com.colofabrix.scala.dixtra.cli.files.GitChanges]]) are processed.
 * @param quiet When true, the unchanged files are not listed.
 */
final case class FormatOptions(
  paths: List[Path],
  configPath: Option[ValidatedNel[String, LoadedConfig]],
  configOverride: Option[ValidatedNel[String, LoadedConfig]],
  maxColumn: Option[Int],
  changedSince: Option[String],
  quiet: Boolean,
)

/**
 * The options of `dixtra validate`.
 *
 * @param paths The files and/or directories whose configurations to validate.
 * @param configPath The configuration file given with `--config-path`, if any: it is validated instead of the
 *                   configurations of the paths.
 */
final case class ValidateOptions(
  paths: List[Path],
  configPath: Option[ValidatedNel[String, LoadedConfig]],
)
