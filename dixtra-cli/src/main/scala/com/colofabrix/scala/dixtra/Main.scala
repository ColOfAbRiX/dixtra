package com.colofabrix.scala.dixtra

import cats.data.*
import cats.effect.*
import cats.syntax.all.*
import com.colofabrix.scala.declinio.IODeclineApp
import com.colofabrix.scala.dixtra.cli.*
import com.colofabrix.scala.dixtra.cli.config.*
import com.colofabrix.scala.dixtra.cli.engine.*
import com.colofabrix.scala.dixtra.cli.files.*
import com.colofabrix.scala.dixtra.model.PathsConfig
import com.monovore.decline.Opts
import java.nio.file.*
import scala.jdk.CollectionConverters.*
import scala.util.Using

/**
 * Command-line entry point for the dixtra formatter.
 *
 * `dixtra format` formats Scala files and/or whole directories in place, `dixtra check` verifies them without writing,
 * and `dixtra validate` validates the configurations instead (see [[com.colofabrix.scala.dixtra.cli.CliParser]]). The
 * exit code is one of [[com.colofabrix.scala.dixtra.cli.ExitCodes]]. Argument parsing is provided by decline via the
 * declinio Cats Effect integration.
 */
object Main extends IODeclineApp[CliCommand] {

  override def name: String =
    "dixtra"

  override def header: String =
    "Opinionated formatter for Scala 3."

  override def version: String =
    BuildInfo.version

  override def options: Opts[CliCommand] =
    CliParser.options

  override def runWithConfig(command: CliCommand): IO[ExitCode] =
    program(command, CliReport.Printer.console, ResultCache.userFile(command.paths))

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
      formatFiles(options, check, printer, cacheFile)

  // The files of the paths, formatted by configuration; with `--changed-since`, only the files changed in git are.
  private def formatFiles(
    options: FormatOptions,
    check: Boolean,
    printer: CliReport.Printer,
    cacheFile: Option[Path],
  ): IO[ExitCode] =
    for
      discov ered          <- SourceFiles.discover(options.paths, PathsConfig.everythin g, None)
      (unreadable, files)    = discovered.partitionMap(identity)
      groups                <- IO.blocking(configGroups(options, files))
      (gitFailures, select) <- selection(options)
      warnings               = groups.flatMap(_._1.toList.flatMap(_.warnings)).distinct
      _                     <- warnings.traverse_(warning => printer.err(s"warning: $warning"))
      cache                 <- cacheFile.fold(IO.pure(ResultCache.disabled))(file => ResultCache.load(file))
      results               <- groups.flatTraverse(
                                 (loaded, group) => formatGroup(options, check, cache, select, loaded, group, printer),
                               )
      _                     <- cacheFile.traverse_(file => saveCache(cache, file, printer))
      code                  <- CliReport.emit(unreadable ++ gitFailures ++ results, check, options.quiet, printer)
    yield code

  // The files grouped by their configuration: the one of `--config-path` for all of them, or else the nearest
  // `.dixtra.conf` of each, with the settings of `--config-override` over it.
  private def configGroups(
    options: FormatOptions,
    files: List[Path],
  ): List[(ValidatedNel[String, LoadedConfig], List[Path])] =
    val grouped = options.configPath.fold(ConfigCli.byNearest(files))(config => List(config -> files))

    grouped.map { (loaded, group) =>
      val overridden = options.configOverride.fold(loaded)(upper => (loaded, upper).tupled.andThen(_.overriddenBy(_)))
      overridden -> group
    }

  // The files of one configuration, then the warnings about the settings that two of its matching `path-overrides` set
  // differently for them. An invalid configuration fails its first file, naming the configuration.
  private def formatGroup(
    options: FormatOptions,
    check: Boolean,
    cache: ResultCache,
    select: Path => Boolean,
    loaded: ValidatedNel[String, LoadedConfig],
    files: List[Path],
    printer: CliReport.Printer,
  ): IO[List[FileResult]] =
    loaded match {
      case Validated.Invalid(errors) =>
        IO.pure(files.headOption.toList.map(FileResult.Failed(_, errors.toList.mkString("; "))))
      case Validated.Valid(config) =>
        for
          results <- FormatRunner(config, options.maxColumn, check, cache).run(files, select)
          _       <- config
                       .overrideWarnings(files.filter(select))
                       .traverse_(warning => printer.err(s"warning: $warning"))
        yield results
    }

  // A cache that cannot be written only costs the next run its time: it is a warning.
  private def saveCache(cache: ResultCache, file: Path, printer: CliReport.Printer): IO[Unit] =
    cache
      .save(file)
      .handleErrorWith(e => printer.err(s"warning: the cache file ${file.toString} cannot be written: ${e.getMessage}"))

  // The files to process: all of them, or with `--changed-since` the ones changed in git in the repository of a path,
  // and a failure for each path whose repository git cannot read.
  private def selection(options: FormatOptions): IO[(List[FileResult], Path => Boolean)] =
    options.changedSince match {
      case None =>
        IO.pure((Nil, _ => true))
      case Some(ref) =>
        options
          .paths
          .traverse(path => GitChanges.selector(ref, path).map(_.leftMap(FileResult.Failed(path, _))))
          .map { selectors =>
            val (failures, changed) = selectors.partitionMap(identity)
            (failures, file => changed.exists(_(file)))
          }
    }

}
