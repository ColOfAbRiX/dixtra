# sbt-dixtra plugin

<!-- Status: existing. Prose contract: architecture-level description - no class-as-subject narration. -->

Read this page before changing the sbt tasks, plugin resolution, classloader isolation or the on-compile hook.

## Purpose

sbt-dixtra is an sbt 2 AutoPlugin that brings the formatter into the build: format, check and validate tasks for source
configurations, plus on-compile formatting. It exists so a project can enforce formatting as part of compiling, not as a
separate manual step.

## Inputs

sbt settings: `dixtraVersion` (which dixtra release to use), `dixtraConfig` (a configuration file instead of nearest
`.dixtra.conf`), `dixtraChangedSince` (a git ref to limit files), `dixtraOnCompile` (format before compile). Tasks run
on the sources of `Compile` and `Test` by default, and on any custom configuration wired in.

## Processing

The plugin is not a dependency of dixtra and does not load dixtra's classes directly. When a task runs:

1. **Resolve.** sbt resolves the dixtra-cli module jars (`dixtraModule_3` at `dixtraVersion`) from the artifact
repository through Coursier. 2. **Isolate.** A fresh `URLClassLoader` per classpath, cached in a `TrieMap` so repeated
runs reuse it, loads `Embedded.run` reflectively. dixtra runs on its own Scala version whatever sbt runs on. 3. **Run.**
The embedded entry parses arguments, runs `dixtra format / check / validate` on the configuration's sources, maps
CliReport output to sbt log levels, and returns the cache file path. 4. **Compile hook.** When `dixtraOnCompile` is on,
sources are formatted before they compile; a file that fails (does not parse, for example) is left to the compiler
rather than failing the build.

## Outputs

Formatted source files (format task), failure when a source is not formatted (check task), validation problems for every
`.dixtra.conf` (validate task), log lines through sbt's logger, and per-project digest cache in the target streams
directory.

## Failure modes

- An invalid configuration fails its files but not the whole task run. - A file that fails to parse is left to the
compiler under `dixtraOnCompile` - the build does not stop for a formatter problem. - The plugin
  never loads dixtra into
sbt's own classloader, so a dixtra version mismatch cannot corrupt the build JVM.

## Invariants

- Plugin and CLI are released independently: the plugin pins `dixtraVersion` at build time and resolves it at task run
time. - One classloader per classpath, cached across runs: repeated tasks do not re-resolve jars. - Configuration is
resolved per file from its nearest `.dixtra.conf`, exactly as the command line does.

## How to verify

- Run the plugin's scripted tests: `sbt sbtDixtra/scripted`.
