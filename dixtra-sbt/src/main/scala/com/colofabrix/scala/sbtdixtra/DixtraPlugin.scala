package com.colofabrix.scala.sbtdixtra

import java.io.File
import java.net.URLClassLoader
import java.util.function.Consumer
import sbt.*
import sbt.Keys.*
import scala.collection.concurrent.TrieMap

/**
 * Formats the Scala sources and the build definition of a project with dixtra.
 *
 * dixtra is not a dependency of the plugin: the plugin resolves it (version `dixtraVersion`, the cli version the plugin
 * was built with, so that the plugin and the cli are released independently) when a task runs and loads it in a class
 * loader of its own, so that dixtra runs on its own Scala version whatever the version of sbt. It runs the dixtra
 * command line (`dixtra format`, `dixtra check` or `dixtra validate`), and so reads the nearest `.dixtra.conf` of each
 * file unless `dixtraConfig` names a configuration file. The exit code of the command line tells a check that found
 * files to format apart from a failure, and the message of a failed task says which of the two it is.
 *
 * `dixtraFormat` and `dixtraCheck` work on the sources of a configuration (`Compile` by default, `Test / dixtraFormat`
 * for the tests); a custom configuration gets them with `inConfig(MyConfig)(DixtraPlugin.configSettings)`.
 */
object DixtraPlugin extends AutoPlugin {

  override def trigger  = allRequirements
  override def requires = plugins.JvmPlugin

  /**
   * The settings and tasks of the plugin.
   */
  object autoImport {
    val dixtraVersion: SettingKey[String] =
      settingKey[String]("The version of dixtra to format with")
    val dixtraConfig: SettingKey[Option[File]] =
      settingKey[Option[File]]("A configuration file, instead of the nearest .dixtra.conf of each file")
    val dixtraChangedSince: SettingKey[Option[String]] =
      settingKey[Option[String]]("A git ref: only the files changed since it, instead of all")
    val dixtraOnCompile: SettingKey[Boolean] =
      settingKey[Boolean]("Format the sources of a configuration before compiling them")
    val dixtraClasspath: TaskKey[Seq[File]] =
      taskKey[Seq[File]]("The jars of dixtra and its dependencies")
    val dixtraFormat: TaskKey[Unit] =
      taskKey[Unit]("Format the Scala sources of a configuration")
    val dixtraCheck: TaskKey[Unit] =
      taskKey[Unit]("Fail when a Scala source of a configuration is not formatted")
    val dixtraFormatAll: TaskKey[Unit] =
      taskKey[Unit]("Format the Scala sources of every configuration, and the build files")
    val dixtraCheckAll: TaskKey[Unit] =
      taskKey[Unit]("Fail when a Scala source of any configuration, or a build file, is not formatted")
    val dixtraValidate: TaskKey[Unit] =
      taskKey[Unit]("Fail when a .dixtra.conf of the project is invalid, reporting every problem of every one")
    val dixtraFormatSbt: TaskKey[Unit] =
      taskKey[Unit]("Format the build definition: the .sbt files, and the sources in project/")
    val dixtraCheckSbt: TaskKey[Unit] =
      taskKey[Unit]("Fail when a file of the build definition is not formatted")
    val dixtraFormatOnly: InputKey[Unit] =
      inputKey[Unit]("Format the given files")
  }

  import autoImport.*

  // The configurations whose sources the *All tasks cover.
  private val allConfigurations =
    ScopeFilter(configurations = inConfigurations(Compile, Test))

  // The class loaders of dixtra, one for each classpath, kept across runs.
  private val loaders =
    TrieMap.empty[Seq[File], ClassLoader]

  // Formats the sources before they are compiled, when `dixtraOnCompile` is on; a file that fails (e.g. one that does
  // not parse) is left to the compiler.
  private val dixtraOnCompileFormat =
    taskKey[Unit]("Format the sources before compiling, if dixtraOnCompile")

  // What a run does with the files: rewrite them, report the ones that are not formatted (naming the task that formats
  // them), or validate the configurations without touching any file.
  private enum Mode {
    case Format
    case Check(formatTask: String)
    case Validate
  }

  private val formatMode   = Def.setting[Mode](Mode.Format)
  private val validateMode = Def.setting[Mode](Mode.Validate)

  // A check whose files the task `task` of the project formats, e.g. `dixtraCore / dixtraFormatAll`.
  private def checkFixedBy(task: String): Def.Initialize[Mode] =
    Def.setting[Mode](Mode.Check(s"${thisProjectRef.value.project} / $task"))

  // A check whose files the `dixtraFormat` of the configuration formats, e.g. `dixtraCore / Test / dixtraFormat`.
  private val checkOfConfiguration =
    Def.setting[Mode](Mode.Check(s"${thisProjectRef.value.project} / ${configuration.value.id} / dixtraFormat"))

  // What a run that fails does: fail the task, or only log a warning.
  private enum OnFailure {
    case Fail, Warn
  }

  // The source directories of a configuration, of `Compile` and `Test`, the build definition, and both of the latter.
  private val sourceDirectories =
    Def.setting(existing(unmanagedSourceDirectories.value))
  private val allSourceDirectories =
    Def.setting(existing(unmanagedSourceDirectories.all(allConfigurations).value.flatten))
  private val buildDefinition =
    Def.setting(buildFiles(baseDirectory.value))
  private val allSourcesAndBuild =
    Def.setting(allSourceDirectories.value ++ buildDefinition.value)
  // The root of the project: what `dixtraValidate` walks for its `.dixtra.conf` files.
  private val projectRoot =
    Def.setting(Seq(baseDirectory.value))

  // The label of a run in the log: the project alone for the project-wide tasks, the project and its configuration for
  // the tasks on the sources of a configuration, e.g. `dixtraCore` and `dixtraCore / Compile`.
  private val projectId =
    Def.setting(thisProjectRef.value.project)
  private val projectAndConfig =
    Def.setting(s"${thisProjectRef.value.project} / ${configuration.value.name}")

  // The summary of a run, as `CliReport` of dixtra writes it: `1 file`, `12 files: 3 formatted, 9 unchanged`, or `2
  // configs: 1 valid, 1 invalid`.
  private val summary =
    """\d+ (files?|configs)(:.*)?""".r

  /**
   * The tasks on the sources of a configuration.
   */
  lazy val configSettings: Seq[Setting[?]] =
    Seq(
      dixtraFormat := Def.uncached(dixtraTask(formatMode, sourceDirectories, projectAndConfig, OnFailure.Fail).value),
      dixtraCheck := Def.uncached(
        dixtraTask(checkOfConfiguration, sourceDirectories, projectAndConfig, OnFailure.Fail).value,
      ),
      dixtraOnCompileFormat := Def.uncached {
        Def
          .taskIf {
            if dixtraOnCompile.value then
              dixtraTask(formatMode, sourceDirectories, projectAndConfig, OnFailure.Warn).value
            else
              ()
          }
          .value
      },
      sources := Def.uncached(sources.dependsOn(dixtraOnCompileFormat).value),
    )

  override lazy val projectSettings: Seq[Setting[?]] =
    val projectWide =
      Seq(
        dixtraVersion      := BuildInfo.dixtraCliVersion,
        dixtraConfig       := None,
        dixtraChangedSince := None,
        dixtraOnCompile    := false,
        dixtraFormatAll := Def.uncached(
          dixtraTask(formatMode, allSourcesAndBuild, projectId, OnFailure.Fail).value,
        ),
        dixtraCheckAll := Def.uncached(
          dixtraTask(checkFixedBy("dixtraFormatAll"), allSourcesAndBuild, projectId, OnFailure.Fail).value,
        ),
        dixtraValidate := Def.uncached(
          dixtraTask(validateMode, projectRoot, projectId, OnFailure.Fail).value,
        ),
        dixtraFormatSbt := Def.uncached(
          dixtraTask(formatMode, buildDefinition, projectId, OnFailure.Fail).value,
        ),
        dixtraCheckSbt := Def.uncached(
          dixtraTask(checkFixedBy("dixtraFormatSbt"), buildDefinition, projectId, OnFailure.Fail).value,
        ),
        dixtraClasspath := Def.uncached {
          val module = BuildInfo.organization % s"${BuildInfo.dixtraModule}_3" % dixtraVersion.value
          dependencyResolution
            .value
            .retrieve(module, None, csrCacheDirectory.value, streams.value.log)
            .fold(warning => sys.error(warning.resolveException.getMessage), identity)
        },
        dixtraFormatOnly := {
          val base = baseDirectory.value
          val files =
            Def
              .spaceDelimited("<files>")
              .parsed
              .map(name => IO.resolve(base, new File(name)))
          val args = arguments(Mode.Format, dixtraConfig.value, None, files)
          val log  = streams.value.log
          run(dixtraClasspath.value, args, cacheFile(streams.value), Mode.Format, OnFailure.Fail, projectId.value, log)
        },
      )
    val perConfiguration = inConfig(Compile)(configSettings) ++ inConfig(Test)(configSettings)

    projectWide ++ perConfiguration

  // Run dixtra in `mode` on `paths`, with the settings of the task's scope, logging the run as `label`.
  private def dixtraTask(
    mode: Def.Initialize[Mode],
    paths: Def.Initialize[Seq[File]],
    label: Def.Initialize[String],
    onFailure: OnFailure,
  ): Def.Initialize[Task[Unit]] =
    Def.task {
      Def.uncached {
        val args = arguments(mode.value, dixtraConfig.value, dixtraChangedSince.value, paths.value)
        run(
          dixtraClasspath.value,
          args,
          cacheFile(streams.value),
          mode.value,
          onFailure,
          label.value,
          streams.value.log,
        )
      }
    }

  // The directories among `directories` that exist, once each.
  private def existing(directories: Seq[File]): Seq[File] =
    directories.distinct.filter(_.isDirectory)

  // The build definition of a project: its .sbt files, and the .sbt and .scala files directly in its project/
  // directory.
  private def buildFiles(base: File): Seq[File] =
    def files(dir: File, extensions: Set[String]): Seq[File] =
      Option(dir.listFiles())
        .toSeq
        .flatten
        .filter { file =>
          val hasKnownExtension = extensions.exists(file.getName.endsWith)
          file.isFile && hasKnownExtension
        }
        .sortBy(_.getName)

    files(base, Set(".sbt")) ++ files(base / "project", Set(".sbt", ".scala"))

  // The command line of dixtra for `paths`, empty when there is nothing to do.
  private def arguments(mode: Mode, config: Option[File], changedSince: Option[String], paths: Seq[File]): Seq[String] =
    if paths.isEmpty then
      Nil
    else
      val subcommand =
        mode match {
          case Mode.Format   => "format"
          case Mode.Check(_) => "check"
          case Mode.Validate => "validate"
        }

      val configFlags  = config.toSeq.flatMap(file => Seq("--config-path", file.getAbsolutePath))
      val changedRef   = if mode == Mode.Validate then None else changedSince
      val changedFlags = changedRef.toSeq.flatMap(ref => Seq("--changed-since", ref))
      val pathFlags    = paths.map(_.getAbsolutePath)

      Seq(subcommand) ++ configFlags ++ changedFlags ++ pathFlags

  // The files a task found formatted, in its own cache directory inside the target directory of the project: dixtra
  // does not format them again until they, their configuration or dixtra change.
  private def cacheFile(streams: TaskStreams): File =
    streams.cacheDirectory / "dixtra-formatted"

  // Run dixtra with `args` on behalf of `label`, remembering the files found formatted in `cacheFile`, failing the task
  // or only logging a warning when the run fails. The failure is a message only: the files at fault are already logged.
  // The exit codes are the ones of the dixtra command line: 1 when a check found files to format, 2 for a command line
  // it rejects, 3 for a failure.
  @SuppressWarnings(Array("org.wartremover.warts.Throw"))
  private def run(
    classpath: Seq[File],
    args: Seq[String],
    cacheFile: File,
    mode: Mode,
    onFailure: OnFailure,
    label: String,
    log: Logger,
  ): Unit =
    if args.nonEmpty then
      val code = invoke(classpath, args, cacheFile, label, log)
      (code, onFailure) match {
        case (0, _)              => ()
        case (_, OnFailure.Warn) => log.warn(failureMessage(code, mode))
        case (_, OnFailure.Fail) => throw new MessageOnlyException(failureMessage(code, mode))
      }

  // What went wrong in a run in `mode` that ended with the exit code `code`.
  private def failureMessage(code: Int, mode: Mode): String =
    (code, mode) match {
      case (1, Mode.Check(formatTask)) =>
        s"dixtra: some files are not formatted; run `$formatTask` to format them"
      case (2, _) =>
        "dixtra: the command line was rejected, its usage is above; is dixtraVersion one this plugin supports?"
      case (_, Mode.Validate) =>
        "dixtra: some configurations are invalid; the problems are listed above"
      case (_, Mode.Check(_)) =>
        "dixtra: some files could not be checked, or a configuration is invalid; the problems are listed above"
      case (_, Mode.Format) =>
        "dixtra: some files could not be formatted, or a configuration is invalid; the problems are listed above"
    }

  // Call `Embedded.run` of dixtra in its own class loader, whose parent is the platform class loader so that nothing of
  // sbt (its Scala library first) is visible to dixtra.
  @SuppressWarnings(Array("org.wartremover.warts.Null"))
  private def invoke(classpath: Seq[File], args: Seq[String], cacheFile: File, label: String, log: Logger): Int =
    val loader =
      loaders.getOrElseUpdate(
        classpath,
        new URLClassLoader(classpath.map(_.toURI.toURL).toArray, ClassLoader.getPlatformClassLoader),
      )

    val entry =
      loader
        .loadClass("com.colofabrix.scala.dixtra.Embedded")
        .getMethod("run", classOf[Array[String]], classOf[Consumer[String]], classOf[Consumer[String]], classOf[String])

    // The level of each line by its prefix, as `CliReport` of dixtra writes it: the summary of the run is prefixed with
    // `label`, the files that are unchanged are logged at debug.
    val out: Consumer[String] =
      line =>
        if line.startsWith("unchanged:") then log.debug(line)
        else if summary.matches(line) then log.info(s"$label: $line")
        else log.info(line)

    val err: Consumer[String] =
      line => if line.startsWith("skipped") || line.startsWith("warning") then log.warn(line) else log.error(line)

    val thread   = Thread.currentThread
    val previous = thread.getContextClassLoader
    thread.setContextClassLoader(loader)

    try {
      entry.invoke(null, args.toArray, out, err, cacheFile.getAbsolutePath) match {
        case code: Integer => code.intValue
        case other         => sys.error(s"dixtra: unexpected result ${String.valueOf(other)}")
      }
    } finally {
      thread.setContextClassLoader(previous)
    }

}
