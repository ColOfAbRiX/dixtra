# AGENTS.md

Guidance for AI agents (and contributors) working on dixtra, an opinionated formatter for
Scala 3. For the contributor workflow (issues, PRs, code of conduct) see
[CONTRIBUTING](.github/CONTRIBUTING.md).

## Architecture

Multi-module sbt 2 build from the root `build.sbt`:

| Module          | Directory           | Role                                                                                               |
| --------------- | ------------------- | ---------------------------------------------------------------------------------------------- |
| `dixtra` (root) | `.`                 | Aggregates the modules; `run` delegates to the CLI.                                    |
| `dixtraCore`    | `dixtra-core/`      | The formatter: parsing (scalameta), rules, rendering, settings. No I/O.                    |
| `dixtraCli`     | `dixtra-cli/`       | Config files, file discovery, reports, on top of core. Builds as a GraalVM native image.   |
| `sbtDixtra`     | `dixtra-sbt/`       | sbt 2 plugin. Loads `dixtra-cli` at task run time in its own classloader.                  |
| `dixtraVsCode`  | `dixtra-vscode/`    | VS Code extension, built with npm.                                                         |
| `dixtraBench`   | `dixtra-bench/`     | JMH benchmarks over a frozen corpus. Not published.                                        |
| —               | `dixtra-microsite/` | Documentation site. **Separate sbt 1.x build** (Laika), not aggregated by the root.        |

- Front-ends (`cli`, `sbt`, `vscode`, `bench`) depend on `core`, never the reverse. `core`
  stays free of I/O.
- The sbt plugin compiles with the Scala version sbt itself uses, which can differ from the
  rest of the build; check `build.sbt` before assuming one version everywhere.
- The formatter's behaviour is pinned by the golden fixtures under
  `dixtra-cli/src/test/resources/golden` (`.dixtra.conf`, `input.scala.txt`,
  `expected.scala.txt` per case) and by `SelfFormatSpec`, which formats dixtra's own sources.
- `TODO.md` is the backlog.

## Build and verify

Run commands from the repo root. The project convention is
`sbt --client --color=false --supershell=false --batch "<command>"`; plain `sbt <command>`
is equivalent.

```
sbt test                       # all tests, all modules
sbt dixtraCheckAll             # the project must be formatted by dixtra itself
sbt doc                        # Scaladoc; CI runs it, so it must pass
sbt "dixtraCore/testOnly <spec>"
sbt sbtDixtra/scripted         # sbt plugin scripted tests
sbt dixtraFormatAll            # format the project's own sources in place
sbt dixtraCli/nativeImage      # GraalVM native executable (needs GRAALVM_HOME)
sbt dixtraVsCode/vscodePackage # VS Code extension (.vsix into dist/)
```

Rules:

- After editing source, compile and run the relevant tests and report the actual results;
  do not claim correctness without a green run.
- Verify locally only: never commit, push or make remote calls as part of testing a change.
- Do not run formatters or scalafix autocorrect as a drive-by; run `dixtraFormatAll` when
  asked, or before pushing when asked to push.
- Publishing (`publishSigned`, `sonaUpload`) needs credentials only CI has; leave it to CI.

## Adding or changing a setting

A setting crosses several layers; update all of them together:

- **Core**: the field and its policy type in `Config.scala`, its default, and the code that
  implements it.
- **CLI config**: the pureconfig reader/writer in `ConfigInstances`, the documented default in
  `reference.conf`, and the entry in `references.aliases.conf`.
- **Tests**: a behaviour spec under `dixtra-core/.../format`, the setting's values in
  `ConfigInvariantSpec`, and the config specs in `dixtra-cli/.../config`.
- **Docs**: the reference page (see below), its entry in `docfx/ReferenceSettings.scala`, and
  a `CHANGELOG.md` bullet.

## Documentation

- **Reference pages** (`dixtra-microsite/docs/docs/reference/*.md`) document each setting as
  a `` ## `group.setting` `` heading, a description with the inline default, one shared
  "Before:" snippet, then one `` ### `group.setting = value` `` subsection per value (one
  backtick pair around the whole assignment).
- **The docfx suite** checks those pages against real formatter output. Running it with
  `DIXTRA_DOCS_WRITE=true` (or `-Ddixtra.docs.write=true`) regenerates the pages instead.
  It parses exactly the shape above: a deviating heading is silently skipped and the check
  passes vacuously, so confirm the suite listed the page's subsections before trusting green.
- `reference.conf` also carries user-facing option docs; keep it consistent with the pages.
- Other doc pages are plain markdown; their code samples are not compiled or checked.
- **Building the site**: first `sbt copyApiDocsToSite` from the root (stages the scaladoc),
  then `sbt --no-global site` from `dixtra-microsite/`. Use `site`, not `laikaSite`, which
  drops the copied scaladoc. `--no-global` avoids global sbt settings meant for the root build.
  To start over use `sbt clean`, not a hand-deleted `target/docs` (Laika caches its render).
  Output lands in `dixtra-microsite/target/docs/site`.
- Internal links and anchors are validated by `site`; a broken one fails the build.
- Theme and layout live in `dixtra-microsite/build.sbt`; page order comes from the
  `directory.conf` files next to the pages.
- Install snippets contain the published version literally (Laika does not substitute inside
  code blocks): bump them together with `DocsVersion`.
- The microsite sub-build's `project/build.properties` and `project/plugins.sbt` must stay
  tracked, or it cannot load from a clean checkout.
- The README stays lean; the microsite is the detailed version.

## Non-obvious failure modes

- **GraalVM major version must match** between the agent that generates
  `reachability-metadata.json` and the image builder (see `project/NativeImage.scala`).
  A mismatch drops the embedded resources and every config load fails at runtime.
- **`publishLocal` with a non-SNAPSHOT version** will not overwrite an existing `ivy.xml`;
  remove `~/.ivy2/local/com.colofabrix.scala/<version>` before republishing.
- **Microsite publishing** is done only when the `gh-pages` branch head has moved to a new
  commit; the workflow step status alone does not prove it.
- **GitHub Actions `if:` expressions** use single-quoted string literals; a double-quoted
  literal invalidates the whole workflow file.

## Versioning and changelog

- Versions follow [Semantic Versioning 2.0.0](https://semver.org/); pre-releases use semver
  identifiers (`1.0.0-RC1`, `1.0.0-RC2`, …).
- `CHANGELOG.md` follows [Common Changelog](https://common-changelog.org/) in its existing
  shape: each user-facing change adds one bullet under the current `## vX.Y.Z (Unreleased)`
  heading, and a release renames it to `## vX.Y.Z (date)`. Released sections are never
  rewritten. Entries describe what changed for users, not internals.

## Code style

- Favour a pure FP approach: cats and cats-effect over OOP.
- Split long expressions into named intermediate `val`s rather than one long line or nested
  expression.
- When destructuring a tuple, using tupled syntax or calling the same function twice, bind
  each result to its own descriptively named `val`.
- Minimal comments: explain non-obvious decisions only; good naming does the rest.
- Tests: compare whole expected values, never a single field of an ADT. Structure each test as
  input vals → expected val → call → assertion, with no comments.
- Pureconfig maps CamelCase to kebab-case splitting at letter/digit boundaries; when a `Config`
  field would mis-map, override it in `ConfigInstances` (see `compat213`).
