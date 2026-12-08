package com.colofabrix.scala.dixtra.cli.config

import cats.data.*
import cats.syntax.all.*
import com.colofabrix.scala.dixtra.Config
import com.colofabrix.scala.dixtra.cli.files.SourceFiles
import com.monovore.decline.Opts
import com.typesafe.config.Config as HoconConfig
import java.nio.file.*
import scala.annotation.tailrec

/**
 * CLI option definitions and the lookup of the configuration file for [[Config]]: the entry point to the loading of
 * configurations, done by `ConfigLoading` over the defaults of `ConfigSchema` with the pureconfig instances
 * [[ConfigInstances]].
 *
 * The configuration of a file is the defaults in `reference.conf` overridden by the nearest `.dixtra.conf` found
 * walking up from the file, or by the file given with `--config-path`; the text given with `--config-override` is
 * applied over either.
 *
 * A configuration states the version of its schema in `config-version`, a semantic version (`1.0.0`). One without it is
 * read as the current version. One with another major version is rejected, one with a newer minor version is read with
 * a warning to update dixtra, and one with a newer patch version is read silently.
 */
object ConfigCli {

  /**
   * The name of the configuration file looked up from the formatted paths.
   */
  val fileName: String = ".dixtra.conf"

  /**
   * The version of the configuration schema this dixtra reads.
   */
  val configVersion: String =
    "1.0.0"

  /**
   * Default configuration loaded from `reference.conf`.
   */
  lazy val default: Config =
    ConfigSchema.default

  // The defaults: `reference.conf` alone, as [[ConfigSchema]] reads them.
  private[cli] lazy val references: HoconConfig =
    ConfigSchema.references

  /**
   * The configuration file given on the command line with `--config-path`, if any. It is loaded but not validated here:
   * an invalid one fails the paths that use it, as an invalid `.dixtra.conf` does, rather than the parsing of the
   * command line.
   */
  lazy val configPathOpts: Opts[Option[ValidatedNel[String, LoadedConfig]]] =
    Opts
      .option[String](
        long = "config-path",
        help = s"Path to a HOCON file to use instead of the nearest $fileName of each file",
        metavar = "file",
      )
      .map(path => loadFile(Paths.get(path)))
      .orNone

  /**
   * The configuration given on the command line with `--config-override`, if any, applied over the configuration of
   * each file. Like `--config-path`, it is loaded but not validated here.
   */
  lazy val configOverrideOpts: Opts[Option[ValidatedNel[String, LoadedConfig]]] =
    Opts
      .option[String](
        long = "config-override",
        help = "Settings in HOCON format, over the configuration of each file",
        metavar = "hocon",
      )
      .map(load(_, workingDirectory))
      .orNone

  /**
   * The configuration file and the overriding settings given on the command line, which cannot be given together.
   */
  lazy val declineOpts: Opts[(Option[ValidatedNel[String, LoadedConfig]], Option[ValidatedNel[String, LoadedConfig]])] =
    (configPathOpts, configOverrideOpts)
      .tupled
      .mapValidated {
        case (Some(_), Some(_)) =>
          "--config-override cannot be used with --config-path: write the overriding settings in the configuration file"
            .invalidNel
        case options =>
          options.validNel
      }

  private def workingDirectory: Path =
    ConfigLoading.workingDirectory

  /**
   * The configuration for `path`: the nearest `.dixtra.conf` in its directory or any parent directory, or the defaults
   * when there is none.
   */
  def discover(path: Path): ValidatedNel[String, LoadedConfig] =
    nearestFile(SourceFiles.directoryOf(path))
      .fold(Validated.validNel[String, LoadedConfig](LoadedConfig.defaults(workingDirectory)))(loadFile)

  /**
   * The nearest `.dixtra.conf` of `path`: in its directory or in any parent directory.
   */
  def nearest(path: Path): Option[Path] =
    nearestFile(SourceFiles.directoryOf(path))

  /**
   * `files` grouped by their configuration, in the order of their first file: the nearest `.dixtra.conf` of each, or
   * the defaults when there is none. Each directory is looked up once, and each configuration file is loaded once.
   */
  def byNearest(files: List[Path]): List[(ValidatedNel[String, LoadedConfig], List[Path])] =
    val nearestOf =
      files
        .flatMap(SourceFiles.directoryOf)
        .distinct
        .map(directory => directory -> nearestFile(Some(directory)))
        .toMap

    val configFile =
      (file: Path) =>
        SourceFiles
          .directoryOf(file)
          .flatMap(nearestOf.get)
          .flatten
    val defaults = Validated.validNel[String, LoadedConfig](LoadedConfig.defaults(workingDirectory))

    files
      .map(configFile)
      .distinct
      .map { found =>
        found.fold(defaults)(loadFile) -> files.filter(configFile(_) == found)
      }

  @tailrec
  private def nearestFile(dir: Option[Path]): Option[Path] =
    dir match {
      case None                                                => None
      case Some(d) if Files.isRegularFile(d.resolve(fileName)) => Some(d.resolve(fileName))
      case Some(d)                                             => nearestFile(Option(d.getParent))
    }

  // Parse a HOCON file of overrides over the defaults: the configuration of a file no override matches.
  private[dixtra] def fromFile(path: Path): ValidatedNel[String, Config] =
    ConfigLoading.fromFile(path)

  // Parse a HOCON string of overrides over the defaults: the configuration of a file no override matches.
  private[dixtra] def fromString(configString: String): ValidatedNel[String, Config] =
    ConfigLoading.fromString(configString)

  /**
   * Load a HOCON file of overrides over the defaults, the globs of its `path-overrides` relative to its directory. Its
   * errors and warnings name the file.
   */
  def loadFile(path: Path): ValidatedNel[String, LoadedConfig] =
    ConfigLoading.loadFile(path)

  /**
   * Load a HOCON string of overrides over the defaults, its aliases resolved (see [[ConfigAliases]]) and the globs of
   * its `path-overrides` relative to `anchor`. An unknown key is not an error: it is dropped, with a warning.
   */
  def load(configString: String, anchor: Path): ValidatedNel[String, LoadedConfig] =
    ConfigLoading.load(configString, anchor)

  // Load a HOCON string over `refs` in place of `reference.conf`: the tests pass a partial one, to check that a key it
  // doesn't have neither fails nor warns.
  private[cli] def load(configString: String, anchor: Path, refs: HoconConfig): ValidatedNel[String, LoadedConfig] =
    ConfigLoading.load(configString, anchor, refs)

  /**
   * The configuration of the files that `matching` overrides match, over `settings`. A setting given different values
   * by two of them takes the value of the most specific one.
   */
  private[cli] def overridden(settings: HoconConfig, matching: List[PathOverride]): ValidatedNel[String, Config] =
    ConfigLoading.overridden(settings, matching)

}
