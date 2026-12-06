package com.colofabrix.scala.dixtra.cli.config

import cats.data.*
import cats.syntax.all.*
import com.colofabrix.scala.dixtra.*
import com.colofabrix.scala.dixtra.cli.config.ConfigInstances.given
import com.colofabrix.scala.dixtra.cli.files.SourceFiles
import com.typesafe.config.{ Config as HoconConfig, * }
import java.nio.file.*
import pureconfig.{ ConfigSource, ConfigWriter }
import scala.io.Source
import scala.jdk.CollectionConverters.*
import scala.util.*

/**
 * Loading a configuration: HOCON parsing, alias resolution, unknown-key warnings, `path-overrides` and the version
 * check, over the defaults of `ConfigSchema`.
 */
private[cli] object ConfigLoading {

  /**
   * Parse a HOCON file of overrides over the defaults: the configuration of a file no override matches.
   */
  def fromFile(path: Path): ValidatedNel[String, Config] =
    loadFile(path).map(_.base)

  /**
   * Parse a HOCON string of overrides over the defaults: the configuration of a file no override matches.
   */
  def fromString(configString: String): ValidatedNel[String, Config] =
    load(configString, workingDirectory).map(_.base)

  /**
   * Load a HOCON file of overrides over the defaults, the globs of its `path-overrides` relative to its directory. Its
   * errors and warnings name the file.
   */
  def loadFile(path: Path): ValidatedNel[String, LoadedConfig] =
    val directory =
      path
        .toAbsolutePath
        .normalize
        .getParent

    Try(Using.resource(Source.fromFile(path.toFile, "UTF-8"))(_.mkString))
      .fold(
        e => Validated.invalidNel(s"Cannot read ${path.toString}: ${FormatError.describe(e)}"),
        load(_, Option(directory).getOrElse(workingDirectory)),
      )
      .bimap(
        _.map(error => s"${path.toString}: $error"),
        loaded =>
          LoadedConfig(
            base = loaded.base,
            settings = loaded.settings,
            overrides = loaded.overrides,
            warnings = loaded.warnings.map(warning => s"${path.toString}: $warning"),
            anchor = loaded.anchor,
            origin = Some(path),
          ),
      )

  /**
   * Load a HOCON string of overrides over the defaults, its aliases resolved (see [[ConfigAliases]]) and the globs of
   * its `path-overrides` relative to `anchor`. An unknown key is not an error: it is dropped, with a warning.
   */
  def load(configString: String, anchor: Path): ValidatedNel[String, LoadedConfig] =
    load(configString, anchor, ConfigSchema.references)

  // Load a HOCON string over `refs` in place of `reference.conf`: the tests pass a partial one, to check that a key it
  // doesn't have neither fails nor warns.
  private[cli] def load(configString: String, anchor: Path, refs: HoconConfig): ValidatedNel[String, LoadedConfig] =
    Try(ConfigFactory.parseString(configString))
      .fold(
        e => Validated.invalidNel(FormatError.describe(e)),
        parsed => Validated.fromEither(loadParsed(parsed, anchor, refs)).toValidatedNel,
      )

  private def loadParsed(parsed: HoconConfig, anchor: Path, refs: HoconConfig): Either[String, LoadedConfig] =
    for
      (written, entries)        <- splitOverrides(parsed)
      defaults                   = ConfigSchema.declared(refs)
      resolved                  <- ConfigAliases.resolve(written, defaults)
      (settings, unknown)        = knownOnly(resolved, defaults, "")
      (merged, versionWarnings) <- supported(settings.withFallback(defaults).resolve())
      base                      <- read(merged)
      compatWarnings             = compat213Warnings(base, settings, merged, "")
      overrides                 <- entries.traverse(entry => pathOverride(entry, settings, defaults))
      overrideWarnings           = overrides.flatMap(_._2)
    yield
      LoadedConfig(
        base,
        settings.withoutPath(ConfigSchema.versionKey),
        overrides.map(_._1),
        unknown ++ versionWarnings ++ compatWarnings ++ overrideWarnings,
        anchor,
        None,
      )

  /**
   * The configuration of the files that `matching` overrides match, over `settings`. A setting given different values
   * by two of them takes the value of the one that wins (see [[byPrecedence]]).
   */
  private[cli] def overridden(settings: HoconConfig, matching: List[PathOverride]): ValidatedNel[String, Config] =
    readSettings(merged(settings, matching))

  /**
   * The settings of `matching` overrides over `settings`, without the defaults, the one that wins over the others (see
   * [[byPrecedence]]).
   */
  private[cli] def merged(settings: HoconConfig, matching: List[PathOverride]): HoconConfig =
    byPrecedence(matching).foldLeft(settings) { (acc, pathOverride) =>
      pathOverride.settings.withFallback(acc)
    }

  /**
   * The configuration of written `settings` over the defaults.
   */
  private[cli] def readSettings(settings: HoconConfig): ValidatedNel[String, Config] =
    Validated.fromEither(read(settings.withFallback(ConfigSchema.references).resolve())).toValidatedNel

  /**
   * The settings that two of `matching` give different values, each with the glob that wins and every other glob whose
   * value it drops, by setting.
   */
  private[cli] def conflicts(matching: List[PathOverride]): List[OverrideConflict] =
    val written =
      byPrecedence(matching).flatMap { pathOverride =>
        pathOverride
          .settings
          .entrySet()
          .asScala
          .toList
          .map(entry => (entry.getKey, pathOverride.glob, entry.getValue.unwrapped))
      }

    written
      .groupBy(_._1)
      .toList
      .sortBy(_._1)
      .flatMap { (key, values) =>
        values
          .lastOption
          .toList
          .flatMap { (_, winner, value) =>
            values.collect { case (_, loser, other) if other != value => OverrideConflict(key, loser, winner) }
          }
      }

  /**
   * The overrides from the weakest to the strongest: the strongest has more literal path segments (see
   * [[PathOverride.literalSegments]]), or as many and is written later in the file.
   */
  private[cli] def byPrecedence(overrides: List[PathOverride]): List[PathOverride] =
    overrides.sortBy(pathOverride => (pathOverride.literalSegments, pathOverride.line))

  // An entry of `path-overrides` as written: its glob, its settings and its line in the file.
  private final case class OverrideEntry(glob: String, settings: HoconConfig, line: Int)

  // The settings outside `path-overrides`, and its entries.
  private def splitOverrides(parsed: HoconConfig): Either[String, (HoconConfig, List[OverrideEntry])] =
    if !parsed.hasPathOrNull(ConfigSchema.overridesKey) then
      Right((parsed, Nil))
    else
      parsed.getValue(ConfigSchema.overridesKey) match {
        case entries: ConfigObject =>
          entries
            .asScala
            .toList
            .sortBy(_._1)
            .traverse {
              case (glob, settings: ConfigObject) =>
                Right(OverrideEntry(glob, settings.toConfig, settings.origin.lineNumber))
              case (glob, _) =>
                Left(s"${ConfigSchema.overridesKey}.\"$glob\" must be a section of settings")
            }
            .map(parsed.withoutPath(ConfigSchema.overridesKey) -> _)
        case _ =>
          Left(s"${ConfigSchema.overridesKey} must be a section of globs, each with its settings")
      }

  // An entry of `path-overrides`, its aliases resolved, checked over `settings`; and the warnings about it.
  private def pathOverride(
    entry: OverrideEntry,
    settings: HoconConfig,
    defaults: HoconConfig,
  ): Either[String, (PathOverride, List[String])] =
    val name = s"${ConfigSchema.overridesKey}.\"${entry.glob}\""

    // The settings an override can set: all but the ones that choose the files and the version
    val eligible =
      defaults
        .withoutPath(ConfigSchema.versionKey)
        .withoutPath(ConfigSchema.overridesKey)
        .withoutPath("paths")

    val loaded =
      for
        resolved        <- ConfigAliases.resolve(entry.settings, eligible)
        (known, unknown) = knownOnly(resolved, eligible, s"$name.")
        merged           = known.withFallback(settings).withFallback(defaults).resolve()
        config          <- read(merged)
        compatWarnings   = compat213Warnings(config, known, merged, s"$name.")
      yield
        (PathOverride(entry.glob, SourceFiles.globRegex(entry.glob), known, entry.line), unknown ++ compatWarnings)

    loaded.left.map(error => s"$name: $error")

  // The sections of the aliases (`if` of `if.braces`): a key under them is a misspelt alias, named in full.
  private lazy val aliasPrefixes: Set[String] =
    ConfigAliases
      .all
      .flatMap { alias =>
        val segments =
          ConfigUtil
            .splitPath(alias.name)
            .asScala
            .toList

        segments
          .indices
          .drop(1)
          .map(i => ConfigUtil.joinPath(segments.take(i).asJava))
      }
      .toSet

  // `settings` without the keys `known` doesn't have, and a warning for each of them, its name after `prefix`.
  private def knownOnly(settings: HoconConfig, known: HoconConfig, prefix: String): (HoconConfig, List[String]) =
    val unknown =
      settings
        .entrySet()
        .asScala
        .toList
        .map(_.getKey)
        .sorted
        .flatMap { key =>
          val segments =
            ConfigUtil
              .splitPath(key)
              .asScala
              .toList

          segments
            .indices
            .map { i =>
              ConfigUtil.joinPath(segments.take(i + 1).asJava)
            }
            .find { path =>
              val isKnown       = Try(known.hasPathOrNull(path)).getOrElse(false)
              val aliasPrefixed = aliasPrefixes.contains(path)
              !isKnown && !aliasPrefixed
            }
        }
        .distinct

    val keptSettings = unknown.foldLeft(settings)(ConfigAliases.without)

    val warnings =
      unknown.map { key =>
        s"unknown setting $prefix$key${ConfigAliases.line(settings.getValue(key))}, ignored"
      }

    (keptSettings, warnings)

  // A warning for each setting of `written` that `compat213` of `config` replaces with another value, its name after
  // `prefix`; `merged` holds the resolved values of `written`.
  private def compat213Warnings(
    config: Config,
    written: HoconConfig,
    merged: HoconConfig,
    prefix: String,
  ): List[String] =
    if !config.compat213 then
      Nil
    else
      val asWritten = settingsOf(config)
      val forced    = settingsOf(config.effective)

      written
        .entrySet()
        .asScala
        .toList
        .map(_.getKey)
        .sorted
        .flatMap { key =>
          val writtenValue = Try(asWritten.getValue(key).unwrapped).toOption
          val forcedValue  = Try(forced.getValue(key).unwrapped).toOption
          val line         = Try(ConfigAliases.line(merged.getValue(key))).getOrElse("")

          (writtenValue, forcedValue) match {
            case (Some(value), Some(forcedTo)) if value != forcedTo =>
              List(s"$prefix$key = ${value.toString}$line is ignored: compat213 forces $key = ${forcedTo.toString}")
            case _ =>
              Nil
          }
        }

  // `config` as HOCON settings, in the shape they are written.
  private def settingsOf(config: Config): HoconConfig =
    ConfigWriter[Config].to(config) match {
      case written: ConfigObject => written.toConfig
      case _                     => ConfigFactory.empty()
    }

  // The configuration `merged` holds: its settings with their values, a key without one read as the default of the
  // schema.
  private def read(merged: HoconConfig): Either[String, Config] =
    ConfigSource
      .fromConfig(
        merged
          .withoutPath(ConfigSchema.overridesKey)
          .withoutPath(ConfigSchema.versionKey)
          .withFallback(ConfigSchema.schemaDefaults),
      )
      .load[Config]
      .left
      .map(_.prettyPrint())

  // The settings of `merged` without their version, when this dixtra reads that version: a different major is not read,
  // a newer minor is read with a hint to update dixtra, a newer patch is read silently. One without a version is read
  // as the current one.
  private def supported(merged: HoconConfig): Either[String, (HoconConfig, List[String])] =
    val written =
      if merged.hasPath(ConfigSchema.versionKey) then
        Try(merged.getString(ConfigSchema.versionKey)).getOrElse("")
      else
        ConfigCli.configVersion

    val writtenVersion         = semver(written)
    val currentVersion         = semver(ConfigCli.configVersion)
    val settingsWithoutVersion = merged.withoutPath(ConfigSchema.versionKey)

    (writtenVersion, currentVersion) match {
      case (None, _) =>
        s"""${ConfigSchema.versionKey} must be a version like "${ConfigCli.configVersion}", not "$written"""".asLeft
      case (Some((writtenMajor, _, _)), Some((currentMajor, _, _))) if writtenMajor != currentMajor =>
        s"${ConfigSchema.versionKey} = $written is not read by this dixtra, which reads ${ConfigCli.configVersion}".asLeft
      case (Some((_, writtenMinor, _)), Some((_, currentMinor, _))) if writtenMinor > currentMinor =>
        val hint =
          s"${ConfigSchema.versionKey} = $written is for a newer dixtra (this one reads ${ConfigCli.configVersion}), update dixtra to read its newest settings"
        (settingsWithoutVersion, List(hint)).asRight
      case _ =>
        (settingsWithoutVersion, Nil).asRight
    }

  // The major, minor and patch numbers of a version like `1.2.3`.
  private def semver(version: String): Option[(Int, Int, Int)] =
    """(\d+)\.(\d+)\.(\d+)"""
      .r
      .unapplySeq(version)
      .flatMap {
        case List(major, minor, patch) =>
          for
            majorNumber <- major.toIntOption
            minorNumber <- minor.toIntOption
            patchNumber <- patch.toIntOption
          yield
            (majorNumber, minorNumber, patchNumber)
        case _ =>
          None
      }

  private[cli] def workingDirectory: Path =
    Paths
      .get("")
      .toAbsolutePath
      .normalize

}
