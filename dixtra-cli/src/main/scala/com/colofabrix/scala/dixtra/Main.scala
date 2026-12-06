package com.colofabrix.scala.dixtra

import cats.data.*
import cats.effect.*
import cats.syntax.all.*
import com.colofabrix.scala.declinio.IODeclineApp
import com.colofabrix.scala.dixtra.cli.*
import com.colofabrix.scala.dixtra.cli.config.*
import com.colofabrix.scala.dixtra.cli.engine.*
import com.colofabrix.scala.dixtra.cli.files.*
import com.monovore.decline.Opts
import java.nio.file.*
import scala.jdk.CollectionConverters.*
import scala.util.Using

/**
 * Command-line entry point for the dixtra formatter.
 *
 * Formats one or more Scala files and/or whole directories in place, or verifies them without writing when `--check` is
 * supplied. Argument parsing is provided by decline via the declinio Cats Effect integration.
 */
object Main extends IODeclineApp[CliOptions] {

  override def name: String =
    "dixtra"

  override def header: String =
    "Opinionated formatter for Scala 3."

  override def version: String =
    BuildInfo.version

  override def options: Opts[CliOptions] =
    CliParser.options

  override def runWithConfig(cliOptions: CliOptions): IO[ExitCode] =
    program(cliOptions, CliReport.Printer.console, ResultCache.userFile(cliOptions.paths))

  /**
   * Format or check the paths of `cliOptions`, reporting each file with `printer`, and return the exit code. The files
   * found formatted are remembered in `cacheFile`, and the next runs with it do not format them again (see
   * [[com.colofabrix.scala.dixtra.cli.engine.ResultCache]]). With `--validate`, no file is formatted: the
   * configurations are validated instead.
   */
  def program(cliOptions: CliOptions, printer: CliReport.Printer, cacheFile: Option[Path]): IO[ExitCode] =
    if cliOptions.validate then
      validate(cliOptions, printer)
    else
      format(cliOptions, printer, cacheFile)

  // `--validate`: every problem of every configuration under the paths, accumulated, then one summary and the exit code
  // - no file is read as a source and none is formatted. A configuration given on the command line replaces the
  // discovery, as it does in a formatting run; a path that is neither a directory nor a file is itself a problem.
  private def validate(cliOptions: CliOptions, printer: CliReport.Printer): IO[ExitCode] =
    val entries =
      cliOptions.config match {
        case Some(config) =>
          IO.pure(List(config))
        case None =>
          IO.blocking {
            val missing =
              cliOptions
                .paths
                .filterNot(path => Files.isDirectory(path) || Files.isRegularFile(path))
                .map(path => Validated.invalidNel[String, LoadedConfig](s"${path.toString}: no such file or directory"))
            val found =
              cliOptions
                .paths
                .flatMap(configurationFiles)
                .distinct
                .sortBy(_.toString)
                .map(ConfigCli.loadFile)

            missing ++ found
          }
      }

    val problemsOf: ValidatedNel[String, LoadedConfig] => List[String] =
      _.fold(
        errors => errors.toList.map(error => s"error: $error"),
        loaded => loaded.warnings.map(warning => s"warning: $warning"),
      )

    for
      loaded  <- entries
      reported = loaded.flatMap(problemsOf)
      invalid  = loaded.count(problemsOf(_).nonEmpty)
      _       <- reported.traverse_(line => printer.err(line))
      _       <- IO.whenA(loaded.nonEmpty)(printer.out(validationSummary(loaded.size, invalid)))
    yield
      if invalid > 0 then ExitCode.Error else ExitCode.Success

  // The summary of a validation run, e.g. `3 configs: 1 valid, 2 invalid`.
  private def validationSummary(total: Int, invalid: Int): String =
    val noun = if total == 1 then "config" else "configs"
    s"$total $noun: ${total - invalid} valid, $invalid invalid"

  // The `.dixtra.conf` files under `path` (or the file itself), skipping the `target` and `.git` directories.
  private def configurationFiles(path: Path): List[Path] =
    if Files.isDirectory(path) then
      Using.resource(Files.walk(path)) { walked =>
        walked
          .iterator()
          .asScala
          .toList
          .filter(
            candidate =>
              Files.isRegularFile(candidate) &&
              candidate.getFileName.toString == ConfigCli.fileName &&
              !candidate.iterator().asScala.exists(segment => segment.toString == "target" || segment.toString == ".git"),
          )
      }
    else if Files.isRegularFile(path) then
      List(path)
    else
      Nil

  private def format(cliOptions: CliOptions, printer: CliReport.Printer, cacheFile: Option[Path]): IO[ExitCode] =
    val configs =
      cliOptions
        .paths
        .map { path =>
          path -> cliOptions.config.getOrElse(ConfigCli.discover(path))
        }

    val warnings =
      configs
        .flatMap((_, loaded) => loaded.toList.flatMap(_.warnings))
        .distinct

    for
      _         <- warnings.traverse_(warning => printer.err(s"warning: $warning"))
      cache     <- cacheFile.fold(IO.pure(ResultCache.disabled))(file => ResultCache.load(file))
      formatted <- configs.traverse((path, loaded) => formatPath(cliOptions, path, loaded, cache).map(loaded -> _))
      conflicts  = formatted.flatMap((loaded, results) => overrideWarnings(loaded, results)).distinct
      _         <- conflicts.traverse_(warning => printer.err(s"warning: $warning"))
      _         <- cacheFile.traverse_(file => saveCache(cache, file, printer))
      code      <- CliReport.emit(formatted.flatMap(_._2), cliOptions.check, cliOptions.quiet, printer)
    yield code

  // The warnings about the settings that two matching `path-overrides` set differently for the files of `results`.
  private def overrideWarnings(loaded: ValidatedNel[String, LoadedConfig], results: List[FileResult]): List[String] =
    val files =
      results.map {
        case FileResult.Unchanged(path)   => path
        case FileResult.Formatted(path)   => path
        case FileResult.WouldFormat(path) => path
        case FileResult.Skipped(path, _)  => path
        case FileResult.Failed(path, _)   => path
      }

    loaded.toList.flatMap(_.overrideWarnings(files))

  // A cache that cannot be written only costs the next run its time: it is a warning.
  private def saveCache(cache: ResultCache, file: Path, printer: CliReport.Printer): IO[Unit] =
    cache
      .save(file)
      .handleErrorWith(e => printer.err(s"warning: the cache file ${file.toString} cannot be written: ${e.getMessage}"))

  // Each path is formatted with the configuration given on the command line, or else with the nearest `.dixtra.conf`
  // above it; with `--changed-since`, only its files changed in git are.
  private def formatPath(
    cliOptions: CliOptions,
    path: Path,
    loaded: ValidatedNel[String, LoadedConfig],
    cache: ResultCache,
  ): IO[List[FileResult]] =
    loaded match {
      case Validated.Invalid(errors) =>
        IO.pure(List(FileResult.Failed(path, errors.toList.mkString("; "))))
      case Validated.Valid(config) =>
        selection(cliOptions, path).flatMap {
          case Left(error) =>
            IO.pure(List(FileResult.Failed(path, error)))
          case Right(select) =>
            FormatRunner(config, cliOptions.maxColumn, cliOptions.check, cache)
              .run(List(path), select)
        }
    }

  // The files of `path` to process: all of them, or with `--changed-since` the ones changed in git.
  private def selection(cliOptions: CliOptions, path: Path): IO[Either[String, Path => Boolean]] =
    cliOptions.changedSince match {
      case None      => IO.pure(Right(_ => true))
      case Some(ref) => GitChanges.selector(ref, path)
    }

}
