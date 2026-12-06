package com.colofabrix.scala.dixtra.cli.engine

import cats.data.*
import cats.effect.IO
import cats.syntax.all.*
import com.colofabrix.scala.dixtra.*
import com.colofabrix.scala.dixtra.cli.config.*
import com.colofabrix.scala.dixtra.cli.files.*
import com.colofabrix.scala.dixtra.model.*
import java.nio.file.Path

/**
 * Applies the formatter to the Scala sources collected from the CLI paths (see
 * [[com.colofabrix.scala.dixtra.cli.files.SourceFiles]]), keeping the formatter core pure.
 *
 * Files are read and formatted in parallel, after the first one alone (see `prepareAll`); the formatted files are then
 * either rewritten atomically (format mode, see [[com.colofabrix.scala.dixtra.cli.files.AtomicFiles]]) or compared
 * without writing (check mode), one after the other in the order they arrived. Every file is processed in isolation:
 * any error while reading, formatting or writing it becomes a
 * [[com.colofabrix.scala.dixtra.cli.files.FileResult.Failed]] and the remaining files are still processed. A Scala 2
 * file is not formatted and becomes a [[com.colofabrix.scala.dixtra.cli.files.FileResult.Skipped]]. A file that `cache`
 * knows as formatted is not formatted again.
 *
 * @param check When true, run in verification mode and never write to disk.
 * @param format The formatting function of each file, applied to its contents, or why the file cannot be formatted (an
 *               invalid configuration for it).
 * @param paths The `paths` of the configuration of each file, and the directory its patterns are relative to for a file
 *              given explicitly (see [[com.colofabrix.scala.dixtra.cli.files.SourceFiles]]), or why the configuration
 *              of the file is invalid.
 * @param settings The configuration of each file as text, for `cache`, or None for a file that is never cached.
 * @param cache The files that earlier runs found formatted.
 */
final class FormatRunner private (
  check: Boolean,
  format: Path => Either[String, String => Either[FormatError, String]],
  paths: Path => Either[String, (PathsConfig, Option[Path])],
  settings: Path => Option[String],
  cache: ResultCache,
) {

  // Like the other `run`, processing every discovered file.
  private[cli] def run(inputs: List[Path]): IO[List[FileResult]] =
    run(inputs, _ => true)

  // Like `runDiscovered`, discovering the files of `inputs` first.
  private[cli] def run(inputs: List[Path], select: Path => Boolean): IO[List[FileResult]] =
    SourceFiles.discover(inputs).flatMap(runDiscovered(_, select))

  /**
   * Process the discovered files, returning one result per file that the `paths` of its configuration select and for
   * which `select` holds (e.g. the files changed in git), in the order the files were discovered. Input paths that
   * cannot be expanded are reported as failures ahead of the per-file results, followed by the invalid configurations,
   * once for each input path.
   */
  def runDiscovered(
    entries: List[Either[FileResult, SourceFiles.SourceFile]],
    select: Path => Boolean,
  ): IO[List[FileResult]] =
    val (failures, files) = entries.partitionMap(identity)
    val filters           = files.distinctBy(_.path).map(file => file -> paths(file.path))

    val selections =
      filters
        .flatMap(_._2.toOption)
        .distinct
        .map((filter, anchor) => (filter, anchor) -> SourceFiles.Selection(filter, anchor))
        .toMap

    val configFailures =
      filters
        .collect { case (file, Left(error)) => FileResult.Failed(file.root.getOrElse(file.path), error) }
        .distinct

    val selected =
      filters.collect {
        case (file, Right(filter)) if selections.get(filter).exists(SourceFiles.isSelected(file, _)) && select(file.path) =>
          file.path
      }

    for
      completions <- prepareAll(selected)
      results     <- completions.sequence
    yield
      failures ++ configFailures ++ results

  // The first file alone, then the others in parallel. The JVM links each lambda call site the first time it runs, and
  // threads that reach an unlinked site together each spin a class for it: formatting every file at once from cold made
  // the threads queue on the class loader for most of the run. Formatting one file first links the common sites once.
  private def prepareAll(files: List[Path]): IO[List[IO[FileResult]]] =
    files match {
      case first :: rest => prepareFile(first).flatMap(done => rest.parTraverse(prepareFile).map(done :: _))
      case Nil           => IO.pure(Nil)
    }

  // Read and format a file, returning the action that completes it: writing the formatted content, or just reporting
  // the result when there is nothing to write.
  private def prepareFile(path: Path): IO[IO[FileResult]] =
    format(path) match {
      case Left(error) =>
        IO.pure(IO.pure(FileResult.Failed(path, error)))
      case Right(formatter) =>
        AtomicFiles
          .read(path)
          .flatMap { source =>
            cache
              .isFormatted(path, settings(path), source)
              .ifM(IO.pure(IO.pure(FileResult.Unchanged(path))), applyFormat(path, source, formatter))
          }
          .handleError(e => IO.pure(FileResult.failed(path, e)))
    }

  private def applyFormat(
    path: Path,
    source: String,
    formatter: String => Either[FormatError, String],
  ): IO[IO[FileResult]] =
    formatSource(source, formatter).map {
      case Left(_: Scala2Error) =>
        IO.pure(FileResult.Skipped(path, "scala 2"))
      case Left(error) =>
        IO.pure(FileResult.failed(path, error))
      case Right(formatted) if formatted == source =>
        cache.formatted(path, settings(path), source).as(FileResult.Unchanged(path))
      case Right(_) if check =>
        IO.pure(FileResult.WouldFormat(path))
      case Right(formatted) =>
        AtomicFiles
          .write(path, formatted)
          .as(FileResult.Formatted(path))
          .handleError(e => FileResult.failed(path, e))
    }

  // A stack overflow is fatal for cats-effect, so it is caught here to keep a single pathological file from aborting
  // the whole run.
  private def formatSource(
    source: String,
    formatter: String => Either[FormatError, String],
  ): IO[Either[FormatError, String]] =
    IO {
      try {
        formatter(source)
      } catch {
        case _: StackOverflowError =>
          Left(UnsafeOutputError("the formatter ran out of stack space on this file"))
      }
    }

}

object FormatRunner {

  // A runner that formats files with `config` in the dialect of each file, selecting them with the configured paths;
  // with `check`, it never writes to disk.
  private[cli] def apply(config: Config, check: Boolean): FormatRunner =
    new FormatRunner(
      check,
      path => Right(dixtra(config, path)),
      _ => Right((config.paths, None)),
      _ => None,
      ResultCache.disabled,
    )

  /**
   * A runner that formats each file with [[Dixtra.format]] in its dialect, with its configuration of `configOf` (see
   * [[com.colofabrix.scala.dixtra.cli.config.ConfigLayers.configFor]]), selecting the files with the paths of that
   * configuration. A file whose configuration is invalid fails.
   *
   * @param configOf The configuration of each file, with its overrides for some files.
   * @param maxColumn The maximum width given on the command line, over the one of every configuration.
   * @param check When true, run in verification mode and never write to disk.
   * @param cache The files that earlier runs found formatted.
   */
  def apply(
    configOf: Path => ValidatedNel[String, ConfigLayers],
    maxColumn: Option[Int],
    check: Boolean,
    cache: ResultCache,
  ): FormatRunner =
    def layers(path: Path): Either[String, ConfigLayers] =
      configOf(path).toEither.leftMap(_.toList.mkString("; "))

    def effective(path: Path): Either[String, Config] =
      layers(path).flatMap { layered =>
        layered
          .configFor(path)
          .toEither
          .bimap(
            _.toList.mkString("; "),
            config => maxColumn.fold(config)(column => Config.withMaxColumn(config, column)),
          )
      }

    new FormatRunner(
      check,
      path => effective(path).map(dixtra(_, path)),
      path => layers(path).map(layered => (layered.base.paths, Some(layered.loaded.anchor))),
      path => effective(path).toOption.map(_.toString),
      cache,
    )

  /**
   * A runner that formats each file with its configuration of `loaded` alone, as the other `apply`.
   */
  def apply(loaded: LoadedConfig, maxColumn: Option[Int], check: Boolean, cache: ResultCache): FormatRunner =
    val layers = Validated.validNel[String, ConfigLayers](ConfigLayers(loaded))
    apply((_: Path) => layers, maxColumn, check, cache)

  // Dixtra with `config`, in the dialect of `path`.
  private def dixtra(config: Config, path: Path): String => Either[FormatError, String] =
    source => Dixtra.format(source, config, SourceDialect.of(path.toString))

  // A runner that formats every file found with `format`; with `check`, it never writes to disk.
  private[cli] def withFormat(check: Boolean, format: String => Either[FormatError, String]): FormatRunner =
    new FormatRunner(check, _ => Right(format), everything, _ => None, ResultCache.disabled)

  // A runner that formats every file found with `format`, except the ones that `cache` knows as formatted with the
  // configuration `settings`.
  private[cli] def withFormat(
    check: Boolean,
    format: String => Either[FormatError, String],
    cache: ResultCache,
    settings: String,
  ): FormatRunner =
    new FormatRunner(check, _ => Right(format), everything, _ => Some(settings), cache)

  // A runner that formats the files that `paths` selects with `format`, given the path and the contents of each file;
  // the patterns relative to each walked directory.
  private[cli] def withFormat(
    check: Boolean,
    format: (Path, String) => Either[FormatError, String],
    paths: PathsConfig,
  ): FormatRunner =
    withFormat(check, format, paths, None)

  // Like the other `withFormat`, the patterns relative to `anchor`, or to each walked directory.
  private[cli] def withFormat(
    check: Boolean,
    format: (Path, String) => Either[FormatError, String],
    paths: PathsConfig,
    anchor: Option[Path],
  ): FormatRunner =
    new FormatRunner(check, path => Right(format(path, _)), _ => Right((paths, anchor)), _ => None, ResultCache.disabled)

  // Every file.
  private def everything: Path => Either[String, (PathsConfig, Option[Path])] =
    _ => Right((PathsConfig.everything, None))

}
