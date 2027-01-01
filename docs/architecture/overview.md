# dixtra — architecture overview

<!-- Status: existing. Describes what the shipped code does. Generated prose; do not edit to mirror source lines. -->

## What the product does

dixtra is an opinionated formatter for Scala 3 source files. A person runs it against files or directories and it
rewrites them in place, or checks that they are already formatted without writing. The formatter does not guess a house
style from the surrounding code: it applies one deterministic set of layout rules, read from configuration, to every
file. It is shipped in four parts that share nothing at runtime except the formatting rules:

- **dixtra-core** is the formatter library: parse, render, normalize, verify. It has no I/O — it turns
  source text into
formatted source text. - **dixtra-cli** is the command-line program (`dixtra format / check / validate`), built as a
GraalVM native executable, that discovers files, groups them by their configuration and formats them. - **sbt-dixtra**
is an sbt 2 AutoPlugin that resolves the dixtra-cli jars at task run time and runs the formatter inside its own
classloader, so the build can format sources before they compile. - **dixtra-vscode** is a VS Code extension that
registers a document-formatting provider for Scala files: on Format Document it spawns the `dixtra` executable and
replaces the editor text with its output.

The formatter never corrupts code. Every file is re-parsed after formatting and compared with the original: if structure
or comments differ, the run reports failure and leaves the file unchanged. Files the tool does not yet support
parse-and-render verbatim through a safety net.

## The shape of the code

The formatter core is pure: `Dixtra.format` takes source text and configuration and returns either formatted text or an
error. Around that core sit four parts that each do one job:

- **formatter-core** — parse the source tree, render it with style rules, normalize the rendered text, restore
formatter-off regions and verify equivalence. - **command line** — discover sources, select git changes, group by
configuration, run each file through the core, write atomically or report, keep a digest cache. - **configuration** —
merge `reference.conf` defaults with the nearest `.dixtra.conf` per file, honor `--config-path`/`--config-override`,
validate schema version. - **hosts** — sbt task wiring and the VS Code extension that calls the native executable.

Each part has a page under `parts/`.

Before changing a part, read its page first: it lists what a change must preserve and how to verify it.

## Data flow

### Format a file (the main flow)

A source file enters as text, leaves as formatted text or an error, and the on-disk file is never changed unless
formatting succeeds.

1. **Read and stabilize.** The bytes are read, a leading byte-order mark is set aside to be written back unchanged, and
line endings are normalized. 2. **Pre-render passes.** Redundant whitespace is collapsed before rendering so the
renderers keep the alignment they add; import blank lines and doc-comment spacing are normalized per configuration. 3.
**Parse.** The text is parsed as Scala 3 with Scalameta. If it only parses as Scala 2, or uses a construct Scala 3
dropped, the file is reported as Scala 2 and skipped — dixtra formats Scala 3 only. 4. **Render.**
The tree is rendered
node by node into text; any construct without a renderer falls back to a safety net that reproduces the source verbatim.
If rendering changed the package clause's brace style, members shift by two columns and the file is rendered a second
time to lay them out. 5. **Normalize.** Post-render text passes run in fixed order: place braces by the configured
indentation style, move trailing comments above their line, enforce `=>` spacing, reflow comments, separate method and
scaladoc groups with blank lines, collapse blank-line runs, align trailing comments last. 6. **Restore formatter-off.**
Regions wrapped in `dixtra: off` / `dixtra: on` markers are spliced back into the output verbatim, exactly as they were
in the source. 7. **Verify.** The output is re-parsed and structurally compared with the original tree: equivalent
structure and preserved comments means success; anything else is `UnsafeOutputError` and the file is left unchanged. 8.
**Write or report.** In `format` mode the result is written atomically (temp file, then rename); in `check` mode nothing
is written and a differing file is reported; the exit code summarizes the run.

### Check, validate and changed-since

`check` runs the same pipeline but never writes: every file that would change is reported and the exit code is failure.
`validate` reads only configuration files — it does not touch sources — and reports every invalid `.dixtra.conf` with
its errors and warnings. `--changed-since` restricts a run to the files git reports as changed since a ref, so large
repos only re-format what moved.

## Cross-cutting behaviour

**Configuration resolution.** The configuration of a file is `reference.conf` defaults, overridden by the nearest
`.dixtra.conf` found walking up from the file's directory, overridden in turn by `--config-override` when given.
`--config-path` replaces discovery entirely for all files; `--config-override` and `--config-path` cannot be combined.
Every configuration carries `config-version` (semantic version 1.0.0): a missing version reads as current, a newer major
version is rejected, a newer minor version reads with a warning, a newer patch version reads silently. Unknown keys are
dropped with a warning. One loaded configuration can apply to many files, each with its own `path-overrides`, so a
project can keep one config file and still treat some directories differently.

**Caching.** Each run remembers the digest of every file it found formatted, keyed by path and by the digest of the
configuration that formatted it. A later run skips cached files entirely — no parse, no render — and invalidates the
cache when the settings change.

**Concurrency.** Files are formatted one at a time at first: the first file links the common JVM call sites once, then
the rest run in parallel so threads do not queue on the class loader. Results are reported in discovery order.

**Error and exit model.** Every per-file problem becomes a `FileResult` (formatted, unchanged, skipped as Scala 2,
failed, would-format). Results accumulate; one summary is printed and the exit code is success (all formatted or already
formatted), failure (invalid config, write failure, equivalence failure) or a code for "would format" in check mode. A
single pathological file that overflows the stack is caught so it cannot abort the whole run.

**Safety invariants.** Formatting is idempotent: formatting an already-formatted file writes nothing. Formatting never
loses structure or comments — equivalence is verified after every run. Files that parse only as Scala 2 are skipped,
never rewritten as invalid Scala 3.

## What must remain true

- Every file that `Dixtra.format` touches round-trips: re-parsing the output gives a structure equivalent to the input,
with comments preserved. - The core performs no I/O: it transforms text in memory, so the CLI, the sbt plugin and the
extension all get identical behaviour from one place. - Every entry point — command line, sbt task,
  extension — resolves
configuration the same way: nearest `.dixtra.conf`, defaults from `reference.conf`, overrides applied last. - The native
executable and the JVM jars are the same formatter, only packaged differently.
