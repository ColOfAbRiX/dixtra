package com.colofabrix.scala.dixtra.cli.config

import cats.data.*
import com.colofabrix.scala.dixtra.Config
import com.typesafe.config.Config as HoconConfig
import java.nio.file.Path
import scala.collection.concurrent.TrieMap
import scala.jdk.CollectionConverters.*
import scala.util.matching.Regex

/**
 * The settings of a `path-overrides` entry: the files its glob matches get them over the rest of the configuration.
 *
 * @param glob The glob as written, relative to the directory of the configuration.
 * @param pattern The glob as a regular expression.
 * @param settings The settings it sets, its aliases resolved and its unknown keys dropped.
 * @param line The line of the configuration where the entry is written, or -1 when it is not known.
 */
final case class PathOverride(glob: String, pattern: Regex, settings: HoconConfig, line: Int) {

  /**
   * How specific the glob is: the number of its path segments without a wildcard, `*` or `?`.
   */
  lazy val literalSegments: Int =
    glob
      .replace('\\', '/')
      .split('/')
      .count(segment => segment.nonEmpty && !segment.exists(c => c == '*' || c == '?'))

}

/**
 * A setting that two matching `path-overrides` entries give different values: the one of `winner` applies.
 *
 * @param key The setting.
 * @param loser The glob whose value is dropped.
 * @param winner The glob whose value applies, the more specific one or, as specific, the one written later.
 */
final case class OverrideConflict(key: String, loser: String, winner: String)

/**
 * A configuration as loaded: the one of every file, and the `path-overrides` that change it for some of them.
 *
 * @param base The configuration of a file that no override matches.
 * @param settings The settings written outside `path-overrides`, which the overrides are applied over.
 * @param overrides The `path-overrides` entries.
 * @param warnings What was ignored while loading, as the unknown keys.
 * @param anchor The directory the globs of the overrides and of `paths` are relative to: the one of the configuration
 *               file, or the working directory for a configuration given as a string.
 * @param origin The configuration file, or None for a configuration given as a string.
 */
final case class LoadedConfig(
  base: Config,
  settings: HoconConfig,
  overrides: List[PathOverride],
  warnings: List[String],
  anchor: Path,
  origin: Option[Path],
) {

  // The configuration of each set of matching overrides, by their globs
  private val combined = TrieMap.empty[List[String], ValidatedNel[String, Config]]

  /**
   * The configuration of `file`: the base one with the settings of every override whose glob matches the path of `file`
   * relative to the anchor. When two matching overrides give a setting different values, the one with more
   * [[PathOverride.literalSegments]] wins, or, as specific, the one written later.
   */
  def configFor(file: Path): ValidatedNel[String, Config] =
    val matching = matchingOverrides(file)

    if matching.isEmpty then
      Validated.valid(base)
    else
      combined.getOrElseUpdate(matching.map(_.glob), ConfigCli.overridden(settings, matching))

  /**
   * A warning for each setting that two overrides matching one of `files` give different values, naming the first of
   * those files, the setting, the two globs and the one that wins.
   */
  def overrideWarnings(files: List[Path]): List[String] =
    val prefix = origin.fold("")(path => s"${path.toString}: ")

    files
      .flatMap { file =>
        ConfigLoading
          .conflicts(matchingOverrides(file))
          .map(_ -> file)
      }
      .distinctBy(_._1)
      .map { (conflict, file) =>
        val loser  = s"${ConfigSchema.overridesKey}.\"${conflict.loser}\""
        val winner = s"${ConfigSchema.overridesKey}.\"${conflict.winner}\""
        val path   = relative(file).getOrElse(file.toString)
        s"$prefix${conflict.key} is set to different values by $loser and $winner for $path, $winner wins"
      }

  /**
   * This configuration with the settings of `upper` over all of its own, its `path-overrides` included: the settings of
   * `--config-override` over the configuration of a file. The `path-overrides` of `upper` are ignored, with a warning.
   */
  def overriddenBy(upper: LoadedConfig): ValidatedNel[String, LoadedConfig] =
    val layered = upper.settings.withFallback(settings)
    val lifted  = overrides.map(entry => entry.copy(settings = upper.settings.withFallback(entry.settings)))
    val ignored = Option.when(upper.overrides.nonEmpty)(s"--config-override: ${ConfigSchema.overridesKey} is ignored")

    ConfigLoading
      .overridden(layered, Nil)
      .map(overriddenBase => copy(overriddenBase, layered, lifted, warnings ++ upper.warnings ++ ignored))

  private def matchingOverrides(file: Path): List[PathOverride] =
    relative(file).fold(List.empty[PathOverride]) { path =>
      overrides.filter(_.pattern.matches(path))
    }

  // The path of `file` relative to the anchor, with `/` between directories, when `file` is inside it.
  private def relative(file: Path): Option[String] =
    val path = anchor.relativize(file.toAbsolutePath.normalize)

    val segments =
      path
        .iterator()
        .asScala
        .map(_.toString)
        .toList

    Option.when(!segments.headOption.contains("..")) {
      segments.mkString("/")
    }

}

object LoadedConfig {

  /**
   * The defaults, with no override.
   */
  def defaults(anchor: Path): LoadedConfig =
    LoadedConfig(ConfigCli.default, com.typesafe.config.ConfigFactory.empty(), Nil, Nil, anchor, None)

}
