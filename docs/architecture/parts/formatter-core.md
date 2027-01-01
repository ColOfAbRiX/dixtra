# Formatter core (dixtra-core)

<!-- Status: existing. Prose contract: architecture-level description — no class-as-subject narration. -->

Read this page before changing formatter rules, the parser, the renderers, normalization or the equivalence check.

## Purpose

dixtra-core is the pure formatter library: it takes Scala 3 source text and configuration and returns formatted text,
without touching the file system. It exists as a separate part so every host — command line, sbt plugin, editor
extension, embedded library — formats identically from one code path.

## Inputs

Source text as a string, a `Config` value holding all formatting settings, and a dialect that decides whether the whole
file is parsed as Scala 3 or probed for Scala 2. No files, no network, no subprocesses.

## Processing

The pipeline runs as transformations on text and trees:

1. **Stabilize.** A leading byte-order mark is set aside to be written back unchanged; line endings are normalized. 2.
**Pre-render.** Redundant whitespace collapses before rendering so renderers keep the alignment they add; import blank
lines and doc-comment spacing are normalized per configuration. 3. **Parse.** Scalameta parses the tree as Scala 3. A
file that only parses as Scala 2, or uses a construct Scala 3 dropped, is reported as Scala 2 and skipped — dixtra
formats Scala 3 only. 4. **Render.** Each tree node renders to text; constructs without a renderer fall back to a safety
net that reproduces the source verbatim, so output never diverges arbitrarily from input. If rendering changed a package
clause's brace style, members shift two columns and the file renders again to lay them out. 5. **Normalize.**
Post-render text passes run in fixed order: place braces by the configured indentation style, move trailing comments
above their line, enforce `=>` spacing, reflow comments, separate method and scaladoc groups with blank lines, collapse
blank-line runs, align trailing comments last — ordering matters because each pass assumes the
  previous one's blank-line
structure. 6. **Restore formatter-off.** `dixtra: off` / `dixtra: on` regions splice back verbatim into the output
exactly as they were in the source. 7. **Verify.** Output is re-parsed and structurally compared with the input tree:
equivalent structure and preserved comments means success; otherwise `UnsafeOutputError`.

## Outputs

Formatted text, or an error: parse error, Scala-2 file, equivalence failure, or internal formatter error. Nothing is
written by this part — writing is the host's job.

## Failure modes

- A file that does not parse is reported with line and column, and left unchanged. - A Scala 2 file is skipped and
reported as such. - An equivalence failure reports `UnsafeOutputError` and leaves the file unchanged — the tool never
silently corrupts code. - A stack overflow on one file is caught and reported for that file only; the rest of the run
continues.

## Invariants

- Round-trip safety: re-parsing formatted output yields structure equivalent to the input, comments preserved. - No I/O
inside the core: identical behaviour from command line, sbt plugin or extension. - Idempotence: formatting an
already-formatted file writes nothing and reports no change.

## How to verify

- Run `sbt test`, or the narrowest `sbt "dixtraCore/testOnly <spec>"`.
- Golden fixtures under `dixtra-cli/src/test/resources/golden` pin formatting behaviour; `SelfFormatSpec` formats
  dixtra's own sources; `sbt dixtraCheckAll` requires the project to be formatted by dixtra itself.
- Equivalence is checked on every run: formatted output is re-parsed and compared with the input tree.
