package com.colofabrix.scala.dixtra.cli.config

import cats.data.*
import com.colofabrix.scala.dixtra.Config
import java.nio.file.Path
import scala.collection.concurrent.TrieMap

/**
 * The configuration of a file: the one discovered for it (or given with `--config-path`) and, over it, the one given
 * with `--config-override`. Every setting of the override beats the same setting of the configuration below it, its
 * `path-overrides` included.
 *
 * @param loaded The configuration discovered for the file, or given with `--config-path`.
 * @param overriding The configuration of `--config-override`, if any.
 * @param base The configuration of a file that no override of either matches.
 */
final class ConfigLayers private (val loaded: LoadedConfig, val overriding: Option[LoadedConfig], val base: Config) {

  // The configuration of each set of matching overrides, by their globs below and above
  private val combined = TrieMap.empty[(List[String], List[String]), ValidatedNel[String, Config]]

  /**
   * What was ignored while loading the configurations, as the unknown keys.
   */
  def warnings: List[String] =
    loaded.warnings ++ overriding.toList.flatMap(_.warnings)

  /**
   * The configuration of `file`: the one of the discovered configuration, with the settings of the override and of its
   * matching `path-overrides` over it.
   */
  def configFor(file: Path): ValidatedNel[String, Config] =
    overriding match {
      case None =>
        loaded.configFor(file)
      case Some(upper) =>
        val lowerGlobs = loaded.matchingOverrides(file).map(_.glob)
        val upperGlobs = upper.matchingOverrides(file).map(_.glob)

        if lowerGlobs.isEmpty && upperGlobs.isEmpty then
          Validated.valid(base)
        else
          combined.getOrElseUpdate((lowerGlobs, upperGlobs), layeredFor(file, upper))
    }

  /**
   * A warning for each setting that two `path-overrides` of one configuration matching one of `files` give different
   * values (see [[LoadedConfig.overrideWarnings]]).
   */
  def overrideWarnings(files: List[Path]): List[String] =
    loaded.overrideWarnings(files) ++ overriding.toList.flatMap(_.overrideWarnings(files))

  private def layeredFor(file: Path, upper: LoadedConfig): ValidatedNel[String, Config] =
    ConfigLoading.readSettings(upper.settingsFor(file).withFallback(loaded.settingsFor(file)))

}

object ConfigLayers {

  /**
   * The configuration `loaded` alone.
   */
  def apply(loaded: LoadedConfig): ConfigLayers =
    new ConfigLayers(loaded, None, loaded.base)

  /**
   * The configuration `upper` over `loaded`, or why the two cannot be read together.
   */
  def layered(loaded: LoadedConfig, upper: LoadedConfig): ValidatedNel[String, ConfigLayers] =
    ConfigLoading
      .readSettings(upper.settings.withFallback(loaded.settings))
      .map(base => new ConfigLayers(loaded, Some(upper), base))

}
