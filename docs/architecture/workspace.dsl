// C4 model of dixtra. Excluded: dixtra-microsite (docs site) and dixtra-bench (JMH) -
// see docs/architecture/README.md for the mapping rules.
workspace "dixtra" "Opinionated formatter for Scala 3" {

  model {

    developer = person "Developer" "Writes Scala 3 code; runs dixtra from a terminal, sbt or VS Code"

    git = softwareSystem "git" "Version control CLI: runs git rev-parse, diff and ls-files for --changed-since" "External system"
    artifactRepo = softwareSystem "Artifact repository" "Maven Central and Sonatype Central Portal: publishes dixtra artifacts; the sbt plugin resolves dixtra-cli jars from it" "External system"
    sbtHost = softwareSystem "sbt 2" "Build tool that hosts the sbt-dixtra plugin" "External system"
    vsCodeHost = softwareSystem "VS Code" "Editor that hosts the dixtra extension" "External system"
    graalvmBuilder = softwareSystem "GraalVM native-image" "Build-time native executable builder for dixtra-cli" "External system"

    dixtraSystem = softwareSystem "dixtra" "Opinionated formatter for Scala 3: one formatter core, three front-ends" {

      // ---------------------------------------------------------------------------------------------
      // Containers
      // ---------------------------------------------------------------------------------------------

      core = container "dixtra-core" "Formatter library: parse, render, normalize, verify. No I/O" "Scala 3, scalameta" {
        corePipeline = component "Format pipeline" "Dixtra.format: pre-render passes, parse, render, normalize, restore formatter:off, verify" "Scala 3"
        coreConfig = component "Config" "Config.scala: all formatting settings, Config.effective and the compat213 brace policy" "Scala 3"
        coreModel = component "Model policies" "model/* (12 files): Construct, Braces, Alignment, Bodies, Chains, Guards, Overflow, Packages, Paths, Sites, BlankLines, Housekeeping" "Scala 3"
        coreParse = component "Parser and dialect" "parseOriginal / parse, SourceDialect, Scala2Syntax, FormatError: scalameta parsing and Scala 2 skip detection" "Scala 3, scalameta"
        coreRender = component "Render orchestrator" "TreeRenderer, ContainerRenderer, PackageRenderer, ExtensionGroupRenderer, SafetyNet fallback, Alignment, ClauseGroups, EndMarkers, Syntax" "Scala 3"

        group "Renderers" {
          coreRenderTerms = component "Term renderers" "render/term/* (16 files): TermRenderer, WhileRenderer, IfElseRenderer, ChainRenderer, LambdaRenderer and the other expression renderers" "Scala 3"
          coreRenderDefinitions = component "Definition renderers" "render/definition/*: DefRenderer, SignatureRenderer, TypeDefRenderer, AssignmentRenderer, ImportRenderer, ArrowGivenRenderer" "Scala 3"
          coreRenderComments = component "Comment renderers" "render/comments/*: CommentedList, CommentGaps, StatementComments" "Scala 3"
          coreRenderContext = component "Render context" "render/context/*: RenderContext, SourceTokens, SourceDocs, Span, Splice" "Scala 3"
        }

        coreDoc = component "Doc IR" "doc/*: minimal fully-decided document IR (Doc) and its Render to string" "Scala 3"
        coreNormalize = component "Normalize facade" "normalize/Normalize.scala: sequences the post-render text passes" "Scala 3"
        coreNormalizePasses = component "Post-render text passes" "BraceStyle, Comment, TrailingComment, ArrowSpacing, MethodSpacing, DocCommentSpacing and BlankLine normalizers" "Scala 3"
        corePreRenderPasses = component "Pre-render text passes" "WhitespaceNormalizer, ImportSpacingNormalizer, DocCommentSpacingNormalizer.glued" "Scala 3"
        coreFormatterOff = component "FormatterOff" "normalize/FormatterOff.scala: restores formatter:off regions verbatim" "Scala 3"
        coreHousekeeping = component "Housekeeping" "normalize/Housekeeping.scala: BOM, line endings and final newline (withLf, separator, withSeparator)" "Scala 3"
        coreSourceEdits = component "Source edit helpers" "normalize/SourceEdits.scala, LineLayout.scala, normalize/comments/*: splice and line-structure helpers shared by renderers and passes" "Scala 3"
        coreVerify = component "Equivalence" "verify/Equivalence.scala: re-parses output, checks structural equivalence and comment preservation" "Scala 3"

        corePipeline -> coreConfig "reads Config.effective settings"
        corePipeline -> coreHousekeeping "strips and restores BOM / line endings"
        corePipeline -> corePreRenderPasses "runs pre-render passes before parsing"
        corePipeline -> coreParse "calls parseOriginal / parse; detects Scala 2"
        corePipeline -> coreRender "renders the parsed tree"
        corePipeline -> coreNormalize "normalizes the rendered text after rendering"
        corePipeline -> coreFormatterOff "restores formatter:off regions"
        corePipeline -> coreVerify "verifies output equivalence"
        coreConfig -> coreModel "holds the model policy types"
        coreNormalize -> coreConfig "reads braces.style, maxColumn, alignment, blankLines"
        coreNormalize -> coreNormalizePasses "runs the post-render passes in order"
        coreNormalizePasses -> coreSourceEdits "uses LineLayout helpers"
        coreNormalizePasses -> corePreRenderPasses "DocCommentSpacingNormalizer is shared with the pre-pass"
        coreVerify -> corePreRenderPasses "reuses WhitespaceNormalizer"
        coreVerify -> coreSourceEdits "reuses SourceEdits helpers"
        coreRender -> coreRenderTerms "dispatches terms to TermRenderer"
        coreRender -> coreRenderDefinitions "dispatches definitions to the definition renderers"
        coreRender -> coreRenderComments "renders comments through CommentedList / CommentGaps / StatementComments"
        coreRender -> coreRenderContext "owns the shared RenderContext"
        coreRender -> coreDoc "builds Doc IR and renders it with doc.Render"
        coreRender -> coreSourceEdits "uses SourceEdits splice helpers"
        coreRender -> coreVerify "verifies every rendered definition and statement"
        coreRenderTerms -> coreRenderContext "receives the shared RenderContext"
        coreRenderTerms -> coreRenderDefinitions "renders nested definitions via the callback"
        coreRenderDefinitions -> coreRenderTerms "renders expression bodies through TermRenderer"
        coreRenderDefinitions -> coreRenderContext "receives the shared RenderContext"
        coreRenderComments -> coreRenderContext "receives the shared RenderContext"
      }

      cli = container "dixtra-cli" "Command line: format / check / validate, configuration, files, reports. Ships as a GraalVM native executable" "Scala 3, cats-effect, GraalVM native image" {
        cliMain = component "Main entry" "Main.scala: IODeclineApp dispatch (format / check / validate), validation flow, grouping by config, report and exit code" "Scala 3, declinio"
        cliEmbedded = component "Embedded entry" "Embedded.scala: Java-type run(args, out, err, cacheFile) for tools that embed dixtra in their JVM" "Scala 3"
        cliParser = component "CLI parser" "CliParser.scala, CliOptions.scala: decline options for format / check / validate" "Scala 3, decline"
        cliConfig = component "Config loading" "cli/config/*: nearest .dixtra.conf discovery, PureConfig loading, aliases, path-overrides, schema version, validation" "Scala 3, PureConfig"
        cliEngine = component "Format engine" "FormatRunner.scala: discovers and formats files (first serially, then in parallel), writes atomically or checks" "Scala 3, cats-effect"
        cliResultCache = component "Result cache" "ResultCache.scala: per-path digest cache in XDG_CACHE_HOME/dixtra/<sha>" "Scala 3"
        cliFiles = component "Files and git" "cli/files/*: SourceFiles discovery, GitChanges (--changed-since), AtomicFiles, FileResult" "Scala 3"
        cliReports = component "Reports and exit codes" "CliReport.scala, ExitCodes.scala: per-file lines, summary, 0/1/2 exit codes" "Scala 3"

        cliMain -> cliParser "parses the command line (CliParser.options)"
        cliMain -> cliConfig "builds config groups (ConfigCli.byNearest) and applies --config-path / --config-override"
        cliMain -> cliEngine "runs each configuration's FormatRunner"
        cliMain -> cliFiles "discovers sources and selects git changes"
        cliMain -> cliReports "emits file results and exit code"
        cliMain -> cliResultCache "loads and saves the per-path cache"
        cliEngine -> cliConfig "takes a LoadedConfig and asks configFor(path)"
        cliEngine -> cliFiles "reads files and writes them atomically"
        cliEngine -> cliResultCache "skips files known formatted and records unchanged files"
        cliParser -> cliConfig "uses ConfigCli.declineOpts / configPathOpts"
        cliConfig -> cliFiles "uses SourceFiles.directoryOf to find the nearest .dixtra.conf"
        cliConfig -> coreConfig "builds a dixtra Config from HOCON" "PureConfig"
        cliReports -> cliFiles "renders FileResult values"
        cliEmbedded -> cliParser "parses args with CliParser.options"
        cliEmbedded -> cliMain "runs Main.program"
        cliEmbedded -> cliReports "wraps out/err Consumers into a CliReport.Printer"
        cliEmbedded -> cliResultCache "defaults the cache file via ResultCache.userFile"
        cliEngine -> corePipeline "calls Dixtra.format on each source" "Scala API"
        cli -> graalvmBuilder "built into a native executable by" "GraalVM native-image"
      }

      sbt = container "sbt-dixtra plugin" "sbt 2 AutoPlugin: dixtraFormat*, dixtraCheck*, dixtraValidate tasks; resolves and loads dixtra-cli jars at task run time" "Scala 3.8.4, sbt 2" {
        sbtPlugin = component "Plugin tasks" "DixtraPlugin: AutoPlugin settings, dixtraFormat* / dixtraCheck* / dixtraValidate / dixtraFormatOnly tasks" "Scala, sbt 2"
        sbtResolver = component "Artifact resolver" "dixtraClasspath: resolves dixtraModule_3 jars through dependencyResolution" "Scala, sbt 2, Coursier"
        sbtInvoker = component "Reflective invoker" "invoke: calls com.colofabrix.scala.dixtra.Embedded.run with args, Consumers and cache file" "Scala, reflection"
        sbtLoader = component "Classloader isolation" "URLClassLoader per classpath with the platform parent, cached in a TrieMap" "Scala, JVM"
        sbtLogBridge = component "Log bridge" "Consumer[String] adapters mapping CliReport prefixes to sbt log levels" "Scala, sbt 2"
        sbtOnCompile = component "On-compile hook" "dixtraOnCompileFormat: formats sources before compile when dixtraOnCompile is true" "Scala, sbt 2"
        sbtCache = component "Cache wiring" "cacheFile: target streams cache directory per project (dixtra-formatted)" "Scala, sbt 2"

        sbtPlugin -> sbtResolver "requests dixtraClasspath (dixtra-cli jars)"
        sbtPlugin -> sbtInvoker "runs dixtra via invoke"
        sbtPlugin -> sbtOnCompile "wires sources to dixtraOnCompileFormat"
        sbtPlugin -> sbtCache "passes cacheFile(streams) to invoke"
        sbtPlugin -> sbtLogBridge "logs the task result through the sbt logger"
        sbtInvoker -> sbtLoader "gets or creates a URLClassLoader" "URLClassLoader"
        sbtInvoker -> sbtLogBridge "passes Consumer callbacks for stdout / stderr" "sbt Logger, Scala consumers"
        sbtInvoker -> sbtCache "passes the cache file path to Embedded.run" "filesystem"
        sbtOnCompile -> sbtInvoker "runs the same dixtraTask path"
        sbtResolver -> artifactRepo "resolves dixtraModule_3 jars" "Coursier, Maven repositories"
        sbtInvoker -> cliEmbedded "loads and calls Embedded.run via reflection" "Java reflection, URLClassLoader"
      }

      vscode = container "dixtra VS Code extension" "Document formatter for Scala files in VS Code" "TypeScript, VS Code API" {
        vscodeActivate = component "Extension host" "activate: creates the log channel, registers the configuration listener and the DocumentFormattingEditProvider" "TypeScript, VS Code API"
        vscodeProvider = component "Formatting provider" "DixtraFormatter: provideDocumentFormattingEdits - save dirty file, format, re-read disk, return one TextEdit" "TypeScript, VS Code API"
        vscodeResolver = component "Executable resolver" "formatFile: dixtra.executablePath, bundled bin/<platform>/dixtra, PATH fallback, --version probe" "TypeScript, Node.js"
        vscodeRunner = component "Process runner" "run: spawns the executable with the format args, collects stdout / stderr and exit code" "TypeScript, node:child_process"
        vscodeChannel = component "Log channel" "vscode.LogOutputChannel dixtra: diagnostics, configuration, version probe" "TypeScript, VS Code API"

        vscodeActivate -> vscodeProvider "registers DocumentFormattingEditProvider for Scala"
        vscodeActivate -> vscodeChannel "creates the log channel; logs configuration on change"
        vscodeProvider -> vscodeResolver "delegates file formatting to formatFile"
        vscodeProvider -> vscodeChannel "logs requests, edits and failures"
        vscodeResolver -> vscodeRunner "runs each candidate executable"
        vscodeResolver -> vscodeChannel "logs candidates, exit code and version"
        vscodeRunner -> cli "spawns dixtra format <file>" "node:child_process"
        vscodeProvider -> vscodeChannel "reports the formatting outcome"
      }

      // ---------------------------------------------------------------------------------------------
      // Data stores
      // ---------------------------------------------------------------------------------------------

      configStore = container "Dixtra config files" ".dixtra.conf (nearest per file), reference.conf defaults, aliases.conf; schema version 1.0.0" "HOCON" {
        tags "Database"
      }
      resultCache = container "CLI result cache" "Digests of files found formatted, one per line, in XDG_CACHE_HOME/dixtra/<sha>" "Text file" {
        tags "Database"
      }
      sourceFiles = container "Scala source files" "Scala 3 sources discovered under the CLI paths; format writes in place, check never writes" "Filesystem" {
        tags "Database"
      }
      sbtCacheStore = container "sbt cache file" "dixtra-formatted digests per project, in the target streams cache directory" "Text file" {
        tags "Database"
      }

      cliConfig -> configStore "reads the nearest .dixtra.conf and validates configs" "HOCON, PureConfig"
      cliResultCache -> resultCache "loads and saves file digests" "filesystem"
      cliFiles -> sourceFiles "discovers, reads and atomically writes Scala sources" "java.nio.file"
      cliFiles -> git "runs git rev-parse / diff / ls-files" "git CLI, ProcessBuilder"
      vscodeProvider -> sourceFiles "re-reads the formatted file from disk" "VS Code workspace.fs"
      sbt -> sbtCacheStore "reads and writes the project cache file" "filesystem"
      sbtHost -> sbt "hosts the plugin" "sbt 2 AutoPlugin"
      vsCodeHost -> vscode "hosts the extension" "VS Code extension host"
      developer -> cli "runs dixtra format / check / validate" "CLI"
      developer -> sbt "runs dixtraFormat* / dixtraCheck* / dixtraFormatOnly / dixtraValidate" "sbt shell"
      developer -> vscode "invokes Format Document" "VS Code UI"
    }

    // -----------------------------------------------------------------------------------------------
    // System context relationships
    // -----------------------------------------------------------------------------------------------

    developer -> sbtHost "runs sbt builds" "sbt 2"
    developer -> vsCodeHost "edits Scala files in VS Code" "VS Code"

    // -----------------------------------------------------------------------------------------------
    // Deployment
    // -----------------------------------------------------------------------------------------------

    development = deploymentEnvironment "Developer workstation" {
      deploymentNode "Developer machine" "Machine where the developer runs dixtra" "Linux, macOS, Windows" {
        containerInstance cli "dixtra native executable" "GraalVM native image"
        containerInstance sourceFiles "Scala sources" "Local filesystem"
        containerInstance configStore "Dixtra config files" "Local filesystem"
        containerInstance resultCache "CLI result cache" "Local user cache"

        deploymentNode "sbt 2 (JVM)" "sbt build JVM" "JDK, sbt 2" {
          containerInstance sbt "sbt-dixtra plugin"
          containerInstance cli "dixtra-cli jars" "JVM jars, isolated URLClassLoader"
        }

        deploymentNode "VS Code" "Editor process" "Electron, Node.js" {
          containerInstance vscode "dixtra extension (.vsix)"
        }
      }
    }

    release = deploymentEnvironment "Release" {
      deploymentNode "GitHub Actions release runner" "Release pipeline: tests, native executables, VSIX" "ubuntu-24.04, GraalVM, sbt, npm" {
        containerInstance cli "dixtra native executable build" "GraalVM native-image"
        containerInstance vscode "VSIX package" "npm"
      }
    }
  }

  // -------------------------------------------------------------------------------------------------
  // Views
  // -------------------------------------------------------------------------------------------------

  views {

    systemContext dixtraSystem {
      include *
      autolayout lr
      title "dixtra - system context"
    }

    container dixtraSystem {
      include *
      autolayout lr
      title "dixtra - containers"
    }

    component core {
      include *
      autolayout lr
      title "dixtra-core - formatter pipeline"
    }

    component cli {
      include *
      autolayout lr
      title "dixtra CLI - command pipeline"
    }

    component sbt {
      include *
      autolayout lr
      title "sbt-dixtra plugin - task pipeline"
    }

    component vscode {
      include *
      autolayout lr
      title "dixtra VS Code extension - formatting channel"
    }

    dynamic cli {
      title "dixtra format - CLI components"
      cliMain -> cliParser "parses the subcommand and options"
      cliMain -> cliConfig "groups files by their config and applies overrides"
      cliMain -> cliFiles "discovers sources and selects git changes"
      cliMain -> cliResultCache "loads and saves the cache"
      cliMain -> cliEngine "runs FormatRunner per configuration group"
      cliEngine -> cliConfig "asks configFor(path)"
      cliEngine -> cliFiles "reads and writes sources atomically"
      cliEngine -> cliResultCache "skips files already known formatted"
      cliEngine -> corePipeline "calls Dixtra.format"
      cliMain -> cliReports "emits results and exit code"
      cliConfig -> configStore "reads and validates .dixtra.conf"
      cliFiles -> sourceFiles "reads and writes Scala sources"
      cliFiles -> git "runs git for --changed-since"
      cliResultCache -> resultCache "loads and saves digests"
    }

    dynamic core {
      title "dixtra-core - format pipeline"
      corePipeline -> coreConfig "reads Config.effective"
      corePipeline -> coreHousekeeping "withLf / separator / withSeparator"
      corePipeline -> corePreRenderPasses "Whitespace, ImportSpacing, DocCommentSpacing.glued"
      corePipeline -> coreParse "parseOriginal / parse"
      corePipeline -> coreRender "TreeRenderer.renderSource"
      corePipeline -> coreNormalize "Normalize the rendered text"
      corePipeline -> coreFormatterOff "restore formatter:off regions"
      corePipeline -> coreVerify "isEquivalentSource"
    }

    dynamic sbt {
      title "dixtraFormat - sbt task"
      sbtPlugin -> sbtResolver "requests dixtraClasspath"
      sbtResolver -> artifactRepo "resolves dixtraModule_3 jars"
      sbtPlugin -> sbtInvoker "calls invoke(classpath, args, cacheFile, ...)"
      sbtInvoker -> sbtLoader "gets or creates the URLClassLoader"
      sbtInvoker -> cliEmbedded "loads and calls Embedded.run via reflection"
      sbtInvoker -> sbtLogBridge "passes out / err Consumer callbacks"
    }

    dynamic vscode {
      title "Format Document - VS Code extension"
      vscodeProvider -> vscodeResolver "formatFile(document.uri.fsPath)"
      vscodeResolver -> vscodeRunner "runs each candidate executable"
      vscodeRunner -> cli "spawns dixtra format <file>"
      vscodeProvider -> sourceFiles "re-reads the formatted file from disk"
      vscodeProvider -> vscodeChannel "logs the outcome"
    }

    deployment * development {
      include *
      autolayout lr
      title "dixtra - deployment (developer workstation)"
    }

    deployment * release {
      include *
      autolayout lr
      title "dixtra - deployment (release pipeline)"
    }

    styles {
      element "Element" {
        background #ffffff
        color #000000
      }
      element "Person" {
        shape Person
        background #08427b
        color #ffffff
      }
      element "Software System" {
        background #1168bd
        color #ffffff
      }
      element "Container" {
        background #438dd5
        color #ffffff
      }
      element "Component" {
        background #85bbf0
        color #000000
      }
      element "Database" {
        shape Cylinder
        background #438dd5
        color #ffffff
      }
      relationship "Relationship" {
        color #707070
      }
    }
  }
}
