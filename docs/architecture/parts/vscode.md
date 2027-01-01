# VS Code extension

<!-- Status: existing. Prose contract: architecture-level description — no class-as-subject narration. -->

Read this page before changing extension activation, Format Document or executable resolution.

## Purpose

The dixtra VS Code extension registers a document-formatting provider for Scala files. On Format Document it saves the
file, spawns the `dixtra` executable with the format arguments, re-reads the formatted file from disk and returns one
text edit replacing the whole document. It exists so formatting is available inside the editor without importing dixtra
as a library.

## Inputs

A VS Code document (Scala language, file on disk), extension settings (`dixtra.executablePath`, `dixtra.arguments`), and
the `dixtra` executable found on disk.

## Processing

1. **Activate.** The extension creates a log channel, registers a configuration-change listener, and registers the
document-formatting provider for `scala`. 2. **Format Document.** The provider saves a dirty document first, then
resolves the executable: configured path, then bundled `bin/<platform>/dixtra`, then `dixtra` on PATH. It spawns `dixtra
format <file>` with the configured extra arguments, collects stdout/stderr/exit code, and re-reads the file from disk.
If the file changed on disk, one whole-document text edit replaces the editor text. 3. **Configure.** Changes to
`dixtra` settings re-log the configuration.

## Outputs

One text edit per Format Document when the file changed on disk, log channel entries, and user-facing information/error
messages.

## Failure modes

- A document not saved to disk is not formatted; the user is told to save first. - No executable found (not configured,
not bundled, not on PATH) fails with a named message telling the user to install binaries or set
`dixtra.executablePath`. - A non-zero exit code from `dixtra` fails with its stderr message; an unstartable executable
tries the next candidate.

## Invariants

- The extension depends on the `dixtra` executable, not on dixtra-core: it spawns a process and reads a file, so it
works with any `dixtra` release that understands `dixtra format <file>`. - The extension never writes itself: `dixtra`
writes atomically; the extension only re-reads what `dixtra` wrote. - Formatting is triggered by the editor (Format
Document), not by save — the extension re-reads after `dixtra` has written.

## How to verify

- Package the extension: `sbt dixtraVsCode/vscodePackage` — packaging fails when a bundled executable is missing or
  does not match the build version. No unit tests exist for the extension; packaging is the check.
