# Packaging

Two artifacts are built from this repository: the GraalVM native image of the CLI (`dixtra-cli`) and the VS
Code extension (`dixtra-vscode`), which bundles that image per platform.

## Artifact freshness

**Packaging targets must build their upstream modules from the current working tree within the same run and
must never consume a previously published or ivy-local jar.** A packaging job that reuses a stale artifact
ships old code and reports success. `vscodePackage` therefore depends on `dixtraCli/nativeImage` and consumes
the file that task returns; it never infers freshness from a previously staged `dist/<platform>` executable.
The built image is copied, not moved, into `dist/<platform>/` so the task's leaf output survives.

A VS Code package exists only when every executable it bundles is there and current: packaging fails, naming
the file, when an executable of `dist/` is missing or does not carry the version of the build. A platform's
package is built on that platform (or in the release workflow); all three are needed for a release.

## The native image

- **The GraalVM major version must match** between the agent that generates `reachability-metadata.json` and
  the image builder (see `project/NativeImage.scala`). GraalVM 21's native-image reader silently ignores a
  `resources` section written as an array (the GraalVM 25 agent format), so config resources such as
  `aliases.conf` and `reference.conf` are not embedded and every config load fails at runtime.
- **Tool locations are resolved from the environment** (`ProgramFiles(x86)`, `ProgramFiles`, `LOCALAPPDATA`,
  `PATH`), never hardcoded as an absolute path with a literal fallback; a missing tool fails with a clear
  message.
- Building the image needs `GRAALVM_HOME`. Publishing (`publishSigned`, `sonaUpload`) needs credentials only
  CI has and is left to CI.

## Decisions

- **The extension bundles a native image, not a JVM launcher.** Startup and download size decide it; the
  cost is per-platform builds, accepted in the release workflow. Rejected: bundling a JRE; it multiplies
  package size and moves JVM-version problems to the user.
- **The extension version is read out of the built package** (manifest and each bundled binary), never
  inferred from build inputs: task wiring is not evidence of what a packaged file holds.
- **`publishLocal` with a non-SNAPSHOT version will not overwrite an existing `ivy.xml`**; remove
  `~/.ivy2/local/com.colofabrix.scala/<version>` before republishing. Recorded because it cost a debugging
  round.
