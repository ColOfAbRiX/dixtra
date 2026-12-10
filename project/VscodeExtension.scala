import sbt.*
import sbt.Keys.*
import scala.sys.process.*

/**
 * Packages the VS Code extension of `dixtra-vscode/` into `.vsix` files with `vsce`.
 *
 * The extension formats the document of the editor with dixtra on Format Document, and npm builds it in the folder of
 * the project. There is one `.vsix` per platform, each bundling only the executable of that platform: the
 * `vscodePackage*` tasks stage the executables of `dist/` into `bin/`, install the npm dependencies, compile the
 * extension and package it into a `.vsix`, again when its inputs change, and copy it into the `dist/` folder of the
 * build. `vscodePackage` packages for every platform with an executable, the other tasks for one platform each.
 */
object VsCodeExtension {

  // The build tasks of the VS Code extension in `dixtra-vscode/`
  @transient
  val vscodePackage =
    taskKey[File]("Package the VS Code extension for every platform with an executable, in the output directory")

  @transient
  val vscodePackageLinux =
    taskKey[File]("Package the VS Code extension for linux-x64, in the output directory")

  @transient
  val vscodePackageWin =
    taskKey[File]("Package the VS Code extension for win32-x64, in the output directory")

  @transient
  val vscodePackageMac =
    taskKey[File]("Package the VS Code extension for darwin-arm64, in the output directory")

  // The executable of a platform: the file name in `dist/<platform>/` and `bin/<platform>/`, and the npm script
  // packaging that platform into its `.vsix`
  private final case class Platform(executable: String, script: String)
  private val platforms =
    Map(
      "linux-x64"    -> Platform("dixtra", "package:linux"),
      "win32-x64"    -> Platform("dixtra.exe", "package:win"),
      "darwin-arm64" -> Platform("dixtra", "package:mac"),
    )

  // The platform of this machine: the only one whose executable the build can produce here
  private def currentPlatform: Option[String] =
    val os    = sys.props("os.name").toLowerCase
    val arch  = sys.props("os.arch").toLowerCase
    val x64   = arch.contains("x86_64") || arch.contains("amd64")
    val arm64 = arch.contains("aarch64") || arch.contains("arm64")

    if os.contains("windows") && x64 then
      Some("win32-x64")
    else if os.contains("mac") && arm64 then
      Some("darwin-arm64")
    else if os.contains("linux") && x64 then
      Some("linux-x64")
    else
      None

  /**
   * The tasks of the extension project: `vscodePackage`, `vscodePackageLinux` and `vscodePackageWin`, which package the
   * extension of `dixtra-vscode/`.
   */
  def settings: Seq[Setting[?]] =
    Seq(
      vscodePackage      := packageExtension(None).value,
      vscodePackageLinux := packageExtension(Some("linux-x64")).value,
      vscodePackageWin   := packageExtension(Some("win32-x64")).value,
      vscodePackageMac   := packageExtension(Some("darwin-arm64")).value,
    )

  /**
   * The build of one `.vsix`: the executable of the current platform is always built from the current sources, upstream
   * of the packaging, and the executables of the other platforms are read from `dist/`, where the machine that can
   * build them put them.
   */
  private def packageExtension(target: Option[String]): Def.Initialize[Task[File]] =
    // The tree of the build: the package follows the sources through the native image it bundles. The task is not
    // cached by sbt, so the warnings of a run always describe the current tree, not the output of a previous one
    Def.uncached(packageBody(target, LocalProject("dixtraCli") / NativeImage.nativeImage))

  private def packageBody(target: Option[String], image: Def.Initialize[Task[File]]): Def.Initialize[Task[File]] =
    Def.task {
      val folder = baseDirectory.value
      val built  = image.value

      // The version of the extension follows the version of the build: when it differs, the first `version` field of
      // `package.json` (the first of the file, the top-level one) is rewritten with it, and committed with it.
      val manifest = folder / "package.json"
      val current  = IO.read(manifest)
      val pattern  = """("version" *: *")[^"]+(")""".r
      val synced   = pattern.replaceFirstIn(current, s"$$1${version.value}$$2")

      if synced != current then
        IO.write(manifest, synced)

      val license = (ThisBuild / baseDirectory).value / "LICENSE"
      val copy    = folder / "LICENSE"

      if !copy.exists() || IO.read(copy) != IO.read(license) then
        IO.copyFile(license, copy)

      // The changelog of the README: the page a user reads lists the releases they can install, written from the
      // changelog of the extension itself
      val log = streams.value.log

      readme(folder, log)

      // The executable of the platform this machine builds comes from the build that just ran, so the package follows
      // the sources without guessing where the layout of sbt left the image; the executables of the other platforms are
      // read from `dist/`, where the machine that can build them put them.
      val dist = (ThisBuild / baseDirectory).value / "dist"

      for platform <- currentPlatform do
        val name        = platforms(platform).executable
        val destination = dist / platform / name

        if !destination.exists() || IO.readBytes(built) != IO.readBytes(destination) then
          IO.createDirectory(destination.getParentFile)
          IO.copyFile(built, destination)

        destination.setExecutable(true, false)

      // The icon of the extension, rendered from the SVG source straight into `bin`, where `vsce` picks it up: the
      // first renderer that works wins. Without a renderer a previously rendered icon is reused, and with none at all
      // the packaging fails. No icon is written to `dist/`.
      val icon = folder / "bin" / "icon.png"

      def renderIcon: Boolean =
        IO.createDirectory(icon.getParentFile)
        // dixtra: off
        val commands =
          Seq(
            Seq(
              "rsvg-convert",
              "-w", "256",
              "-h", "256",
              (folder / "icon.svg").getPath,
              "-o", icon.getPath,
            ),
            Seq(
              "convert",
              "-background", "none",
              (folder / "icon.svg").getPath,
              "-resize", "256x256",
              icon.getPath,
            ),
            Seq(
              "npx",
              "--yes",
              "@resvg/resvg-js-cli",
              (folder / "icon.svg").getPath,
              icon.getPath,
              "--fit-width", "256",
              "--fit-height", "256",
            ),
          )
        // dixtra: on

        commands.exists { command =>
          log.info(s"rendering the icon with ${command.head}")
          scala.util.Try(Process(command, Some(folder)).!).toOption.contains(0) && icon.exists()
        }

      if !renderIcon && !icon.exists() then
        throw new MessageOnlyException(
          "The icon of the extension could not be rendered: no renderer among rsvg-convert, convert and resvg, and no previously rendered one",
        )

      // What `vsce` packages must live inside the extension folder: the executables of `dist` are staged into `bin`
      // next to the icon rendered above (nothing from `dist` reaches the repository, it is ignored). The executable of
      // the platform being packaged is required, the others are left out of the package by its ignore file.
      val payload = folder / "bin"

      def stage(platform: String): Option[File] =
        val name   = platforms(platform).executable
        val source = dist / platform / name
        val staged = payload / platform / name

        if source.exists() then
          IO.createDirectory(staged.getParentFile)
          if !staged.exists() || IO.readBytes(source) != IO.readBytes(staged) then
            IO.copyFile(source, staged)

          staged.setExecutable(true, false)
          Some(staged)
        else
          None

      val wanted   = target.fold(platforms.keySet.toSeq)(Seq(_))
      val stagedBy = wanted.map(platform => platform -> stage(platform)).toMap

      // A package exists only when every platform it bundles has its executable: the package of a platform needs its
      // own, the package of every platform needs all of them
      wanted
        .filter(stagedBy(_).isEmpty)
        .foreach { platform =>
          throw new MessageOnlyException(
            s"no $platform executable ${dist / platform / platforms(platform).executable}: " +
              "build it with sbt dixtraCli/nativeImage, on a machine of that platform or in the release workflow",
          )
        }

      // A package never bundles an executable that is not built from the version of the build: the executable of a
      // platform this machine cannot build is read from `dist/`, where a machine that can build it put it, and the
      // version of the build is embedded in the native image
      stagedBy
        .toSeq
        .sortBy(_._1)
        .foreach { (platform, executable) =>
          executable.foreach { file =>
            if !embeds(file, version.value) then
              throw new MessageOnlyException(
                s"the $platform executable $file holds no ${version.value}: build it again with sbt dixtraCli/nativeImage, " +
                  s"on a $platform machine or in the release workflow",
              )
          }
        }

      // The file listing what the packaging leaves out: one platform of `bin` per target, none for the package of every
      // platform, which bundles them all.
      val ignore = folder / target.fold(".vscodeignore")(platform => s".vscodeignore.$platform")

      if !ignore.exists() then
        throw new MessageOnlyException(s"no ${ignore.getName} in ${folder.getName}: it lists what the packaging skips")

      val extensionName =
        """"name"\s*:\s*"([^"]+)""""
          .r
          .findFirstMatchIn(current)
          .map(_.group(1))
          .getOrElse("dixtra-vscode")

      val vsix =
        folder / target.fold(s"$extensionName-${version.value}.vsix") { platform =>
          s"$extensionName-$platform-${version.value}.vsix"
        }

      val script = target.fold("package")(platform => platforms(platform).script)

      def build(): Unit =
        IO.delete(vsix)
        npmBuild(folder, log, "install", "--no-fund", "--no-audit")
        npmBuild(folder, log, "run", script)

        if !vsix.exists() then
          throw new MessageOnlyException(s"npm run $script produced no ${vsix.getName}")

      // The inputs of the build: the sources of the extension, its manifest and configuration, the page and the
      // changelog a user reads, the icon source, the ignore file of the target, and the executables and the icon staged
      // above.
      val sources =
        ((folder / "src") ** "*.ts").get() ++
        Seq(
          folder / "package.json",
          folder / "tsconfig.json",
          folder / "icon.svg",
          folder / "README.md",
          folder / "CHANGELOG.md",
          ignore,
        ) ++
        wanted.flatMap(
          platform =>
            Seq(dist / platform / platforms(platform).executable, payload / platform / platforms(platform).executable),
        ) ++
        (if icon.exists() then Seq(icon) else Seq.empty)

      val cached =
        FileFunction.cached(streams.value.cacheDirectory / s"vscode-package-${target.getOrElse("all")}", FilesInfo.hash) { _ =>
          build()
          Set(vsix)
        }

      val packaged =
        cached(sources.toSet)
          .find(_.exists())
          .getOrElse {
            build()
            vsix
          }

      // The `.vsix` is copied into `dist/` alongside the executables: the task returns the copy, while the folder one
      // stays as the raw output of vsce.
      val out = dist / packaged.getName

      if !out.exists() || IO.readBytes(packaged) != IO.readBytes(out) then
        IO.createDirectory(dist)
        IO.copyFile(packaged, out)

      out
    }

  private def npmBuild(folder: File, log: Logger, arguments: String*): Unit =
    val npm =
      if sys.props("os.name").toLowerCase.contains("windows") then
        Seq("cmd", "/c", "npm") ++ arguments
      else
        Seq("npm") ++ arguments

    log.info(s"npm ${arguments.mkString(" ")}")

    val exitCode = Process(npm, Some(folder)).!

    if exitCode != 0 then
      throw new MessageOnlyException(s"npm ${arguments.mkString(" ")} failed with exit code $exitCode")

  // Writes the `## Changelog` section of the README with the four most recent releases of the extension, taken from its
  // own changelog: the page lists the versions a user can install, the changelog keeps the whole history
  private def readme(folder: File, log: Logger): Unit =
    val changelog = folder / "CHANGELOG.md"
    val page      = folder / "README.md"
    val start     = "<!-- changelog:start -->"
    val end       = "<!-- changelog:end -->"

    if changelog.exists() && page.exists() then
      val sections =
        IO
          .read(changelog)
          .linesIterator
          .dropWhile(!_.startsWith("## "))
          .foldLeft(List.empty[List[String]]) { (sections, line) =>
            if line.startsWith("## ") then
              List(line) :: sections
            else
              sections match {
                case head :: tail => (head :+ line) :: tail
                case Nil          => Nil
              }
          }
          .reverse
          .take(4)

      val block =
        sections
          .map { section =>
            val heading =
              section
                .head
                .stripPrefix("## ")
                .trim
            val entries =
              section
                .tail
                .map(_.trim)
                .filter(_.startsWith("* "))

            (s"### $heading" :: "" :: entries).mkString("\n")
          }
          .mkString("\n\n")

      val content = IO.read(page)
      val from    = content.indexOf(start)
      val to      = content.indexOf(end)

      if from >= 0 && to > from then
        val updated = content.take(from + start.length) + "\n" + block + "\n" + content.drop(to)

        if updated != content then
          IO.write(page, updated)
          log.info(s"updated the changelog of ${page.getName}")

  // True when the bytes of `file` hold `text`: a native image holds the version of the build it was made from
  private def embeds(file: File, text: String): Boolean =
    val bytes = IO.readBytes(file)

    new String(bytes, java.nio.charset.StandardCharsets.ISO_8859_1).contains(text)

}
