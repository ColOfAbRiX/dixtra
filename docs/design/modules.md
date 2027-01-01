# Modules

## Map

| Module | Directory | Role |
|--------|-----------|------|
| `dixtra` (root) | `.` | Aggregates the modules; `run` delegates to the CLI |
| `dixtraCore` | `dixtra-core/` | Parsing (scalameta), rules, rendering, settings. No I/O |
| `dixtraCli` | `dixtra-cli/` | Config files, file discovery, reports. Builds as a GraalVM native image |
| `sbtDixtra` | `dixtra-sbt/` | sbt 2 plugin. Loads `dixtra-cli` at task run time in its own classloader |
| `dixtraVsCode` | `dixtra-vscode/` | VS Code extension, built with npm |
| `dixtraBench` | `dixtra-bench/` | JMH benchmarks over a frozen corpus. Not published |
| - | `dixtra-microsite/` | Docs site (Laika). Separate sbt 1.x build, not aggregated |

## Dependency rule

Front-ends (`cli`, `sbt`, `vscode`, `bench`) depend on `core`, never the reverse. Everything the formatter
decides - parse, normalize, render, settings - lives in `core` as pure functions over strings and `Config`.
Anything that touches the file system, the environment or a build tool lives in a front-end.

## Decisions

- **The core performs no I/O.** It makes the formatter testable without a file system, keeps the native image
  small (no I/O reachability surface in `core`), and lets the sbt plugin and the CLI share one formatter with
  no runtime coupling. Rejected: a "service" layer in core that writes files; it pulled file policy
  (encoding, line endings, atomic moves) into code that benchmarks and tests must then mock.
- **The sbt plugin loads `dixtra-cli` in its own classloader at task run time.** The plugin compiles with the
  Scala version sbt uses, which differs from the rest of the build; shading the CLI into the plugin would fix
  one version pairing and break on the next sbt Scala upgrade. Rejected: depending on `dixtraCore` only and
  reimplementing config loading in the plugin; config semantics would then have two implementations to keep
  in sync (see [config-loading.md](config-loading.md)).
- **The microsite is a separate sbt 1.x build** (see [docs-site.md](docs-site.md) for the Laika constraint).
- **Benchmarks run over a frozen corpus** in `dixtra-bench`; the corpus is checked in so results compare
  across commits. Rejected: benchmarking over the repository's own sources, which change every commit.
