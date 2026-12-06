package com.colofabrix.scala.dixtra.cli.config

import cats.data.*
import cats.effect.IO
import cats.syntax.all.*
import com.colofabrix.scala.dixtra.cli.files.SourceFiles
import java.nio.file.*
import scala.annotation.tailrec

/**
 * The configuration of each formatted file: the nearest `.dixtra.conf` in its directory or in a directory above it (the
 * defaults when there is none), or the one given with `--config-path`; and over it the one given with
 * `--config-override`. Each directory is looked up once, and each configuration file is loaded once.
 */
object ConfigResolver {

  /**
   * The configuration of every file of `files`, as a lookup.
   *
   * @param files The files to format.
   * @param configPath The configuration given with `--config-path`, which applies to every file instead of the lookup.
   * @param configOverride The configuration given with `--config-override`, over the one of each file.
   */
  def resolve(
    files: List[Path],
    configPath: Option[ValidatedNel[String, LoadedConfig]],
    configOverride: Option[ValidatedNel[String, LoadedConfig]],
  ): IO[Path => ValidatedNel[String, ConfigLayers]] =
    configPath match {
      case Some(explicit) =>
        val layers = layered(explicit, configOverride)
        IO.pure(_ => layers)
      case None =>
        IO.blocking(discovered(files, configOverride))
    }

  private def discovered(
    files: List[Path],
    configOverride: Option[ValidatedNel[String, LoadedConfig]],
  ): Path => ValidatedNel[String, ConfigLayers] =
    val directories = files.flatMap(SourceFiles.directoryOf).distinct
    val nearest     = directories.foldLeft(Map.empty[Path, Option[Path]])((known, dir) => nearestFrom(dir, Nil, known))
    val configFiles =
      nearest
        .values
        .toList
        .distinct

    val layers =
      configFiles
        .map { configFile =>
          val loaded =
            configFile.fold(
              Validated.validNel[String, LoadedConfig](LoadedConfig.defaults(ConfigLoading.workingDirectory)))(
              ConfigCli.loadFile,
            )
          configFile -> layered(loaded, configOverride)
        }
        .toMap

    val defaults =
      layered(Validated.validNel(LoadedConfig.defaults(ConfigLoading.workingDirectory)), configOverride)

    file => {
      val configFile =
        SourceFiles
          .directoryOf(file)
          .flatMap(nearest.get)
          .flatten
      layers.getOrElse(configFile, defaults)
    }

  // `known` with the nearest configuration file of `dir`, and of every directory of `chain` below it on the way up.
  @tailrec
  private def nearestFrom(dir: Path, chain: List[Path], known: Map[Path, Option[Path]]): Map[Path, Option[Path]] =
    known.get(dir) match {
      case Some(found) =>
        known ++ chain.map(_ -> found)
      case None =>
        val candidate = dir.resolve(ConfigCli.fileName)
        val parent    = Option(dir.getParent)

        if Files.isRegularFile(candidate) then
          known ++ (dir :: chain).map(_ -> Some(candidate))
        else
          parent match {
            case Some(above) => nearestFrom(above, dir :: chain, known)
            case None        => known ++ (dir :: chain).map(_ -> None)
          }
    }

  // The configuration `loaded`, with the one of `--config-override` over it.
  private def layered(
    loaded: ValidatedNel[String, LoadedConfig],
    configOverride: Option[ValidatedNel[String, LoadedConfig]],
  ): ValidatedNel[String, ConfigLayers] =
    configOverride match {
      case None =>
        loaded.map(ConfigLayers(_))
      case Some(overriding) =>
        val named = overriding.leftMap(_.map(error => s"--config-override: $error"))
        (loaded, named).tupled.andThen((lower, upper) => ConfigLayers.layered(lower, upper))
    }

}
