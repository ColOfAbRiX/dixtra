package com.colofabrix.scala.dixtra

import cats.data.*
import cats.effect.*
import cats.syntax.all.*
import com.colofabrix.scala.dixtra.cli.*
import com.colofabrix.scala.dixtra.cli.config.*
import com.colofabrix.scala.dixtra.cli.engine.*
import com.colofabrix.scala.dixtra.cli.files.*
import com.monovore.decline.Help
import java.nio.file.*
import scala.jdk.CollectionConverters.*
import scala.util.Using

/**
 * Command-line entry point for the dixtra formatter.
 *
 * `dixtra format` formats Scala files and/or whole directories in place, `dixtra check` verifies them without writing,
 * and `dixtra validate` validates the configurations instead (see [[com.colofabrix.scala.dixtra.cli.CliParser]]). The
 * exit code is one of [[com.colofabrix.scala.dixtra.cli.ExitCodes]].
 */
object Main extends IOApp {

  override def run(args: List[String]): IO[ExitCode] =
    CliParser.parse(args) match {
      case Left(help) =>
        val printer    = CliReport.Printer.console
        val printUsage = if help.errors.isEmpty then printer.out else printer.err
        printUsage(help.toString).as(usageExitCode(help))
      case Right(command) =>
        program(command, CliReport.Printer.console, ResultCache.userFile(command.paths))
    }

  /**
   * The exit code of a command line that printed its usage `help`: a success for `--help`, a usage error otherwise.
   */
  def usageExitCode(help: Help): ExitCode =
    if help.errors.isEmpty then ExitCodes.success else ExitCodes.usage

  /**
   * Run `command`, reporting each file with `printer`, and return the exit code. The files found formatted are
   * remembered in `cacheFile`, and the next runs with it do not format them again (see
   * [[com.colofabrix.scala.dixtra.cli.engine.ResultCache]]).
   */
  def program(command: CliCommand, printer: CliReport.Printer, cacheFile: Option[Path]): IO[ExitCode] =
    command match {
      case CliCommand.Format(options)   => format(options, check = false, printer, cacheFile)
      case CliCommand.Check(options)    => format(options, check = true, printer, cacheFile)
      case CliCommand.Validate(options) => validate(options, printer)
      case CliCommand.Version           => printer.out(BuildInfo.version).as(ExitCodes.success)
    }

  // Every problem of every configuration of the paths, accumulated, then one summary and the exit code - no file is
  // read as a source and none is formatted. A configuration given on the command line replaces the discovery, as it
  // does in a formatting run; a path that is neither a directory nor a file is itself a problem.
  private def validate(options: ValidateOptions, printer: CliReport.Printer): IO[ExitCode] =
    val entries =
      options.configPath match {
        case Some(config) =>
          IO.pure(List(config))
        case None =>
          IO.blocking {
            val missing =
              options
                .paths
                .filterNot(path => Files.isDirectory(path) || Files.isRegularFile(path))
                .map(path => Validated.invalidNel[String, LoadedConfig](s"${path.toString}: no such file or directory"))
            val found =
              options
                .paths
                .flatMap(path => configurationFiles(path) ++ applyingConfiguration(path))
                .map(_.toAbsolutePath.normalize)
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
      if invalid > 0 then ExitCodes.failure else ExitCodes.success

  // The summary of a validation run, e.g. `3 configs: 1 valid, 2 invalid`.
  private def validationSummary(total: Int, invalid: Int): String =
    val noun = if total == 1 then "config" else "configs"
    s"$total $noun: ${total - invalid} valid, $invalid invalid"

  // The `.dixtra.conf` files under `path`, skipping the `target` and `.git` directories; or the file itself, when it is
  // not a Scala source.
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
    else if Files.isRegularFile(path) && !SourceFiles.isScalaSource(path) then
      List(path)
    else
      Nil

  // The configuration that formatting `path` would use: the nearest `.dixtra.conf` at or above it.
  private def applyingConfiguration(path: Path): List[Path] =
    if Files.isDirectory(path) || SourceFiles.isScalaSource(path) then ConfigCli.nearest(path).toList
    else Nil

  // An invalid configuration given on the command line fails the run before any file is read.
  private def format(
    options: FormatOptions,
    check: Boolean,
    printer: CliReport.Printer,
    cacheFile: Option[Path],
  ): IO[ExitCode] =
    val commandLineErrors =
      options.configPath.toList.flatMap(_.fold(_.toList, _ => Nil)) ++
      options.configOverride.toList.flatMap(_.fold(_.toList.map(error => s"--config-override: $error"), _ => Nil))

    if commandLineErrors.nonEmpty then
      commandLineErrors.traverse_(error => printer.err(s"failed: $error")).as(ExitCodes.failure)
    else
      formatPaths(options, check, printer, cacheFile)

  // Each file is formatted with the nearest `.dixtra.conf` above it, or the configuration given with `--config-path`,
  // and the settings of `--config-override` over either; with `--changed-since`, only the files changed in git are.
  private def formatPaths(
    options: FormatOptions,
    check: Boolean,
    printer: CliReport.Printer,
    cacheFile: Option[Path],
  ): IO[ExitCode] =
    for
      discovered <- options.paths.traverse(path => SourceFiles.discover(List(path)).map(path -> _))
      files       = discovered.flatMap(_._2.collect { case Right(file) => file.path })
      configOf   <- ConfigResolver.resolve(files, options.configPath, options.configOverride)
      warnings    = files.flatMap(file => configOf(file).toList.flatMap(_.warnings)).distinct
      _          <- warnings.traverse_(warning => printer.err(s"warning: $warning"))
      cache      <- cacheFile.fold(IO.pure(ResultCache.disabled))(file => ResultCache.load(file))
      runner      = FormatRunner(configOf, options.maxColumn, check, cache)
      results    <- discovered.flatTraverse((path, entries) => formatPath(options, path, entries, runner))
      conflicts   = overrideWarnings(configOf, results)
      _          <- conflicts.traverse_(warning => printer.err(s"warning: $warning"))
      _          <- cacheFile.traverse_(file => saveCache(cache, file, printer))
      code       <- CliReport.emit(results, check, options.quiet, printer)
    yield code

  // The warnings about the settings that two matching `path-overrides` set differently for the files of `results`, from
  // the configuration of each file.
  private def overrideWarnings(
    configOf: Path => ValidatedNel[String, ConfigLayers],
    results: List[FileResult],
  ): List[String] =
    val files =
      results.map {
        case FileResult.Unchanged(path)   => path
        case FileResult.Formatted(path)   => path
        case FileResult.WouldFormat(path) => path
        case FileResult.Skipped(path, _)  => path
        case FileResult.Failed(path, _)   => path
      }

    val layered = files.flatMap(file => configOf(file).toOption.map(_ -> file))

    layered
      .map(_._1)
      .distinct
      .flatMap(layers => layers.overrideWarnings(layered.collect { case (other, file) if other eq layers => file }))
      .distinct

  // A cache that cannot be written only costs the next run its time: it is a warning.
  private def saveCache(cache: ResultCache, file: Path, printer: CliReport.Printer): IO[Unit] =
    cache
      .save(file)
      .handleErrorWith(e => printer.err(s"warning: the cache file ${file.toString} cannot be written: ${e.getMessage}"))

  // The files found from `path`, all of them or with `--changed-since` the ones changed in git.
  private def formatPath(
    options: FormatOptions,
    path: Path,
    entries: List[Either[FileResult, SourceFiles.SourceFile]],
    runner: FormatRunner,
  ): IO[List[FileResult]] =
    selection(options, path).flatMap {
      case Left(error)   => IO.pure(List(FileResult.Failed(path, error)))
      case Right(select) => runner.runDiscovered(entries, select)
    }

  // The files of `path` to process: all of them, or with `--changed-since` the ones changed in git.
  private def selection(options: FormatOptions, path: Path): IO[Either[String, Path => Boolean]] =
    options.changedSince match {
      case None      => IO.pure(Right(_ => true))
      case Some(ref) => GitChanges.selector(ref, path)
    }

}
