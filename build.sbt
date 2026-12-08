import org.typelevel.scalacoptions.ScalacOptions

// Released with the Scala 3 LTS version
val scala3Version = "3.9.0"

// The sbt plugin is built for sbt 2.0, with the Scala version sbt 2.0 runs on
val sbtScalaVersion = "3.8.4"

ThisBuild / organization := "com.colofabrix.scala"
ThisBuild / version      := "1.0.0-RC2"

Global / run / fork := true
Global / tpolecatExcludeOptions ++=
  Set(
    ScalacOptions.warnUnusedImports,
    ScalacOptions.warnUnusedPrivates,
    ScalacOptions.warnUnusedLocals,
    ScalacOptions.privateKindProjector,
  )

// The settings of the Scala 3 projects
lazy val scala3Settings =
  Seq(
    scalaVersion  := scala3Version,
    scalacOptions += "-Wall",
    // The compile-only options (plugins, wartremover, semanticdb) only produce warnings in scaladoc
    Compile / doc / scalacOptions := Seq("-project", name.value, "-project-version", version.value),
    semanticdbEnabled             := true,
    semanticdbVersion             := scalafixSemanticdb.revision,
    javaOptions                   += "-Dfile.encoding=UTF-8",
    Test / fork                   := true,
    Compile / wartremoverErrors   := Warts.unsafe,
    Test / wartremoverErrors      := Nil,
    Test / wartremoverWarnings    := Nil,
    Test / scalacOptions ~= (_.filterNot(_.startsWith("-P:wartremover:"))),
  )

// The settings for publishing to Maven Central, via the Sonatype Central Portal
// (scala-sbt.org/2.x/docs/en/recipes/central.html). `publishSigned` stages the signed artifacts locally, then
// `sonaUpload` (or `sonaRelease`) uploads them to the Central Portal.
lazy val publishSettings =
  Seq(
    homepage             := Some(uri("https://github.com/ColOfAbRiX/dixtra")),
    organizationName     := "ColOfAbRiX",
    organizationHomepage := Some(uri("https://github.com/ColOfAbRiX")),
    licenses             := List(License.MIT),
    scmInfo := Some(
      ScmInfo(
        uri("https://github.com/ColOfAbRiX/dixtra"),
        "scm:git@github.com:ColOfAbRiX/dixtra.git",
      ),
    ),
    developers := List(
      Developer(
        "ColOfAbRiX",
        "Fabrizio Colonna",
        "colofabrix@tin.it",
        uri("https://github.com/ColOfAbRiX"),
      ),
    ),
    pomIncludeRepository := { _ => false },
    publishMavenStyle    := true,
    // The Central Portal rejects the legacy POM style of sbt plugins, so disable it for all the published projects
    sbtPluginPublishLegacyMavenStyle := false,
    versionScheme                    := Some("early-semver"),
    publishTo := {
      val centralSnapshots = "https://central.sonatype.com/repository/maven-snapshots/"
      if version.value.endsWith("-SNAPSHOT") then Some("central-snapshots" at centralSnapshots)
      else localStaging.value
    },
  )

// The build: it only aggregates the projects. `run` runs the command line.
lazy val dixtra =
  project
    .in(file("."))
    .aggregate(dixtraCore, dixtraCli, dixtraBench, sbtDixtra, dixtraVsCode)
    .settings(
      name                      := "dixtra",
      scalaVersion              := scala3Version,
      publish / skip            := true,
      Compile / run / aggregate := false,
      Compile / run             := (dixtraCli / Compile / run).evaluated,
    )

// The formatter alone: the formatting of a source text by a configuration
lazy val dixtraCore =
  project
    .in(file("dixtra-core"))
    .settings(scala3Settings)
    .settings(
      name        := "dixtra-core",
      description := "The dixtra formatter for Scala 3: the formatting of a source text by a configuration.",
      libraryDependencies ++= List(
        "org.scalameta" %% "scalameta"                % "4.17.4",
        "org.scalatest" %% "scalatest-shouldmatchers" % "3.2.20" % Test,
        "org.scalatest" %% "scalatest-wordspec"       % "3.2.20" % Test,
      ),
    )
    .settings(publishSettings)

// The command line: the configuration files, the files to format and the reports, on top of the formatter.
// `nativeImage` builds it as a GraalVM native executable (see project/NativeImage.scala).
lazy val dixtraCli =
  project
    .in(file("dixtra-cli"))
    .dependsOn(dixtraCore % "compile->compile;test->test")
    .enablePlugins(BuildInfoPlugin)
    .settings(scala3Settings)
    .settings(
      name                := "dixtra-cli",
      description         := "The dixtra command line: the configuration files, the files to format and the reports.",
      buildInfoKeys       := Seq[BuildInfoKey](version),
      buildInfoPackage    := "com.colofabrix.scala.dixtra",
      wartremoverExcluded += (Compile / sourceManaged).value,
      libraryDependencies ++= List(
        "com.colofabrix.scala"  %% "declinio"                      % "2.0.0",
        "com.github.pureconfig" %% "pureconfig-core"               % "0.17.11",
        "com.github.pureconfig" %% "pureconfig-generic-scala3"     % "0.17.11",
        "com.monovore"          %% "decline"                       % "2.6.2",
        "org.scalatest"         %% "scalatest-shouldmatchers"      % "3.2.20" % Test,
        "org.scalatest"         %% "scalatest-wordspec"            % "3.2.20" % Test,
        "org.typelevel"         %% "cats-core"                     % "2.13.0",
        "org.typelevel"         %% "cats-effect-testing-scalatest" % "1.8.0"  % Test,
        "org.typelevel"         %% "cats-effect"                   % "3.7.1",
      ),
    )
    .settings(
      NativeImage.settings("com.colofabrix.scala.dixtra.Main", "dixtra"),
    )
    .settings(
      // The runs traced for the native-image metadata: every option, and each kind of result, on a copy of the sources
      NativeImage.nativeImageRuns := {
        val build = (ThisBuild / baseDirectory).value
        scratch => {
          val sources = scratch / "src"
          val src     = sources.getAbsolutePath

          IO.copyDirectory(build / "dixtra-core" / "src" / "main" / "scala", sources / "core")
          IO.copyDirectory(build / "dixtra-cli" / "src" / "main" / "scala", sources / "cli")
          IO.copyFile(build / "build.sbt", sources / "build.sbt")
          IO.write(sources / ".dixtra.conf", "config-version = 1.0.0\nscaladoc.align-tags = true\n")
          IO.write(scratch / "Old.scala", "object Old {\n  def f() { println(1) }\n}\n")
          IO.write(scratch / "Broken.scala", "object Broken {\n")

          Seq(
            Seq("--version"),
            Seq("--help"),
            Seq(),
            Seq("format", "--help"),
            Seq("check", src),
            Seq("format", src),
            Seq("format", "--config-override", "max-column = 80, braces.style = allman", "-w", "100", src),
            Seq("check", "--config-path", (sources / ".dixtra.conf").getAbsolutePath, src),
            Seq("format", "--config-override", "unknown-key = 1", src),
            Seq("format", (scratch / "Old.scala").getAbsolutePath, (scratch / "Broken.scala").getAbsolutePath),
            Seq("check", "--changed-since", "HEAD", (build / "dixtra-cli" / "src").getAbsolutePath),
            Seq("validate", scratch.getAbsolutePath),
          )
        }
      },
    )
    .settings(publishSettings)

// The JMH benchmarks of the formatter and of its hotspots, on a frozen corpus. Not published. Run them, with the bytes
// allocated per operation, saving the results:
//   sbt "dixtraBench/Jmh/run -prof gc -rf json -rff <results.json> [benchmark regex]"
lazy val dixtraBench =
  project
    .in(file("dixtra-bench"))
    .dependsOn(dixtraCore)
    .enablePlugins(JmhPlugin)
    .settings(scala3Settings)
    .settings(
      name                        := "dixtra-bench",
      publish / skip              := true,
      Compile / wartremoverErrors := Nil,
      Compile / scalacOptions ~= (_.filterNot(_.startsWith("-P:wartremover:"))),
    )

// The sbt plugin. It does not depend on dixtra at build time: it resolves dixtra when it runs and loads it in a class
// loader of its own, so that dixtra keeps its Scala version inside sbt.
lazy val sbtDixtra =
  project
    .in(file("dixtra-sbt"))
    .enablePlugins(SbtPlugin, BuildInfoPlugin)
    .settings(
      name                          := "sbt-dixtra",
      description                   := "The sbt plugin of dixtra: it formats the Scala sources on compile.",
      scalaVersion                  := sbtScalaVersion,
      scalacOptions                 += "-Wall",
      Compile / wartremoverErrors   := Warts.unsafe,
      semanticdbEnabled             := true,
      semanticdbVersion             := scalafixSemanticdb.revision,
      Compile / doc / scalacOptions := Seq("-project", name.value, "-project-version", version.value),
      buildInfoPackage              := "com.colofabrix.scala.sbtdixtra",
      buildInfoKeys :=
        Seq[BuildInfoKey](
          organization,
          version,
          "dixtraModule"     -> (dixtraCli / moduleName).value,
          "dixtraCliVersion" -> (dixtraCli / version).value,
        ),
      scriptedLaunchOpts ++=
        Seq("-Xmx1024M", s"-Dplugin.version=${version.value}") ++
        // The scripted builds do not inherit the options of the sbt launcher (`/etc/sbt/sbtopts`): they are given the
        // redirected homes of the caches again, when the launcher runs with them.
        Seq("sbt.ivy.home", "sbt.boot.directory", "sbt.coursier.home", "sbt.global.base").flatMap { key =>
          Option(System.getProperty(key)).map(value => s"-D$key=$value")
        },
      scriptedBufferLog    := false,
      scriptedDependencies := scriptedDependencies.dependsOn(dixtraCore / publishLocal, dixtraCli / publishLocal).value,
    )
    .settings(publishSettings)

// The VS Code extension: it formats the document of the editor with dixtra on Format Document, and npm builds it in
// this folder. `vscodePackage` installs the npm dependencies, compiles the extension and packages it into a `.vsix`,
// again when its sources change.
lazy val dixtraVsCode =
  project
    .in(file("dixtra-vscode"))
    .settings(
      name           := "dixtra-vscode",
      scalaVersion   := scala3Version,
      publish / skip := true,
    )
    .settings(VsCodeExtension.settings)

// Stages the API documentation produced by this build for the standalone microsite project (dixtra-microsite/, an
// independent sbt 1.x build): CI copies it into the site before pushing
lazy val copyApiDocsToSite = taskKey[Unit]("Stage API docs into dixtra-microsite/api-docs")
copyApiDocsToSite := Def.uncached {
  val coreDoc    = (dixtraCore / Compile / doc).value
  val cliDoc     = (dixtraCli / Compile / doc).value
  val stagingDir = (ThisBuild / baseDirectory).value / "dixtra-microsite" / "api-docs"
  IO.copyDirectory(coreDoc, stagingDir / "core", overwrite = true)
  IO.copyDirectory(cliDoc, stagingDir / "cli", overwrite = true)
}
