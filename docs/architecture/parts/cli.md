# Command line (dixtra-cli)

<!-- Status: existing. Prose contract: architecture-level description — no class-as-subject narration. -->

Read this page before changing CLI commands, file discovery, reports, exit codes or the result cache.

## Purpose

dixtra-cli is the standalone program (`dixtra format / check / validate`), shipped as a GraalVM native executable. It
discovers sources, groups them by configuration, runs each through the formatter core, and either writes them
atomically, reports what would change, or validates configurations. It is one deployable: no stores of its own beyond
the digest cache, no network, no external service.

## Inputs

Paths on the command line (files, directories, globs), subcommand (`format`, `check`, `validate`), and optional flags
(`--config-path`, `--config-override`, `--changed-since`, `--max-column`, `--quiet`). The nearest `.dixtra.conf` of each
file supplies configuration unless `--config-path` replaces discovery.

## Processing

1. **Discover.** Source files are found under the paths; unreadable paths are reported as failures up front. 2. **Group
by configuration.** Each file gets the configuration of its nearest `.dixtra.conf`, or the defaults; files sharing a
configuration run together. 3. **Select.** With `--changed-since`, only files git reports changed since a ref are
processed; otherwise all discovered files. 4. **Format each file.** The first file alone links the JVM call sites once,
then the rest run in parallel. Each file is read, checked against the digest cache (a known-formatted file is not
formatted again), formatted through the core, and — in format mode — written atomically: temp file,
  then rename, so a
crash never leaves a half-written file. In check mode nothing is written; a differing file is reported. A Scala 2 file
is skipped. One invalid configuration fails its files but not the whole run. 5. **Report.** Results are emitted in
discovery order with per-file lines and one summary; the exit code summarizes the run.

## Outputs

Formatted files on disk (format mode), per-file results and a summary on stdout/stderr, an exit code (success / failure
/ would-format), and an updated digest cache.

## Failure modes

- Invalid configuration for a path fails that path's files, naming the configuration; other files continue. - A write
failure on one file is reported for that file only. - A cache file that cannot be written is a warning, not a failure:
the run only loses its speed benefit next time. - git unreadable for `--changed-since` fails the affected paths, naming
why.

## Invariants

- Atomic writes: a file is either fully replaced or untouched. - Cache invalidation: changing settings invalidates the
digest cache, so new rules are never applied to stale digests. - One summary and one exit code per run, regardless of
how many files were processed.

## How to verify

- Run `sbt test`, or the narrowest `sbt "dixtraCli/testOnly <spec>"`; the golden fixtures under
  `dixtra-cli/src/test/resources/golden` pin end-to-end formatting.
- `sbt dixtraCheckAll` runs the CLI against the project's own sources.
