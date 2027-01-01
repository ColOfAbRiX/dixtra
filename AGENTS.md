# AGENTS.md

Guidance for AI agents (and contributors) working on dixtra, an opinionated formatter for Scala 3. For the contributor
workflow (issues, PRs, code of conduct) see [CONTRIBUTING](.github/CONTRIBUTING.md).

## Architecture

Multi-module sbt 2 build from the root `build.sbt`. The design reasoning behind it - module contracts, the settings
pipeline, config loading, `compat213`, packaging and the docs site - lives in [docs/design/](docs/design/); update the
matching page when a cross-module contract or design decision changes.

| Module          | Directory           | Role                                                                       |
|-----------------|---------------------|----------------------------------------------------------------------------|
| `dixtra` (root) | `.`                 | Aggregates the modules; `run` delegates to the CLI.                        |
| `dixtraCore`    | `dixtra-core/`      | The formatter: parsing (scalameta), rules, rendering, settings. No I/O.    |
| `dixtraCli`     | `dixtra-cli/`       | Config files, file discovery, reports. Builds as a GraalVM native image.   |
| `sbtDixtra`     | `dixtra-sbt/`       | sbt 2 plugin. Loads `dixtra-cli` at task run time in its own classloader.  |
| `dixtraVsCode`  | `dixtra-vscode/`    | VS Code extension, built with npm.                                         |
| `dixtraBench`   | `dixtra-bench/`     | JMH benchmarks over a frozen corpus. Not published.                        |
| -               | `dixtra-microsite/` | Docs site (Laika). **Separate sbt 1.x build**, not aggregated by the root. |

- Front-ends (`cli`, `sbt`, `vscode`, `bench`) depend on `core`, never the reverse. `core` stays free of I/O. - The sbt
plugin compiles with the Scala version sbt itself uses, which can differ from the rest of the build; check `build.sbt`
before assuming one version everywhere. - The formatter's behaviour is pinned by the golden fixtures under
`dixtra-cli/src/test/resources/golden` (`.dixtra.conf`, `input.scala.txt`, `expected.scala.txt` per case) and by
`SelfFormatSpec`, which formats dixtra's own sources. - `TODO.md` is the backlog.

## Architecture tooling

Architecture docs live in `docs/` (index: `docs/README.md`): a C4 model (`docs/architecture/ workspace.dsl`), a
narrative (`docs/architecture/overview.md` + `docs/architecture/parts/`), ADRs (`docs/adr/`), and no wiremap model -
dixtra is a single offline CLI, so wiremap would give one node and zero edges (see `docs/architecture/README.md`,
exclusion rules). Generated output (`docs/architecture/export/`) is gitignored: regenerate, never hand-edit or commit.

Before changing an area, read its page first - each part page states what a change must preserve and how to verify
it:

| Area (change keywords) | Read first |
|------------------------|------------|
| formatter rules, parser, renderers, normalize, equivalence | `docs/architecture/parts/formatter-core.md` |
| CLI commands, file discovery, reports, exit codes, cache | `docs/architecture/parts/cli.md` |
| configuration, `.dixtra.conf`, overrides, config schema | `docs/architecture/parts/config.md` |
| sbt tasks, plugin, classloader | `docs/architecture/parts/sbt-plugin.md` |
| VS Code extension, Format Document, executable resolution | `docs/architecture/parts/vscode.md` |

Keep every part up to date. When your change fires a trigger, do the action and the verify:

| Trigger | Action | Verify |
|---------|--------|--------|
| Code adds/removes/rewires a subsystem, endpoint, external call, store or deployable | Update `workspace.dsl` and the affected `parts/` page | `structurizr validate` exits 0; exports regenerated and inspected; coverage table in `docs/architecture/README.md` reconciles |
| A runtime flow changes (command, trigger, stage order) | Update the matching dynamic view and the flow narrative | Every flow has a dynamic view; prose stage order matches the code |
| A decision is made, reversed or superseded | New or updated ADR in `docs/adr/`; fix the linked design page first | Record and page agree; `docs/adr/README.md` index updated |
| A module appears or disappears | Re-run the survey; update the coverage table | No empty cells |
| First code lands in a formerly empty project | Survey the code; flip `planned` to built; add wiremap anchors if present | `wiremap check` (when present); table reconciles |
| Config/exit/error policy changes | Update the cross-cutting narrative section | Prose audit passes |
| Prose paragraph whose nouns are all identifiers | Rewrite at transformation level | prose audit passes |

Commands (from the repo root): `structurizr validate -workspace docs/architecture/workspace.dsl` `structurizr export
-workspace docs/architecture/workspace.dsl -format mermaid -output docs/architecture/export` `structurizr export
-workspace docs/architecture/workspace.dsl -format static -output docs/architecture/export/static`

How to write the narrative (purpose → inputs → processing → outputs → failures → invariants → how to
verify; never code-level narration) is in `docs/architecture/README.md` and `docs/architecture/overview.md`.


## Build and verify

Run commands from the repo root. The project convention is `sbt --client --color=false --supershell=false --batch
"<command>"`; plain `sbt <command>` is equivalent.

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

- After editing source, compile and run the relevant tests and report the actual results; do not claim correctness
without a green run. - Verify locally only: never commit, push or make remote calls as part of testing a change. - Do
not run formatters or scalafix autocorrect as a drive-by; run `dixtraFormatAll` when asked, or before pushing when asked
to push. - Publishing (`publishSigned`, `sonaUpload`) needs credentials only CI has; leave it to CI.

## Adding or changing a setting

A setting crosses several layers; update all of them together:

- **Core**: the field and its policy type in `Config.scala`, its default, and the code that implements it. - **CLI
config**: the pureconfig reader/writer in `ConfigInstances`, the documented default in `reference.conf`, and the entry
in `references.aliases.conf`. - **Tests**: a behaviour spec under `dixtra-core/.../format`, the setting's values in
`ConfigInvariantSpec`, and the config specs in `dixtra-cli/.../config`. - **Docs**: the reference page (see below), its
entry in `docfx/ReferenceSettings.scala`, and a `CHANGELOG.md` bullet.

## Documentation

- **Reference pages** (`dixtra-microsite/docs/docs/reference/*.md`) document each setting as a `` ## `group.setting` ``
heading, a description with the inline default, one shared "Before:" snippet, then one `` ### `group.setting = value` ``
subsection per value (one backtick pair around the whole assignment). - **The docfx suite** checks those pages against
real formatter output. Running it with `DIXTRA_DOCS_WRITE=true` (or `-Ddixtra.docs.write=true`) regenerates the pages
instead. It parses exactly the shape above: a deviating heading is silently skipped and the check passes vacuously, so
confirm the suite listed the page's subsections before trusting green. - `reference.conf` also carries user-facing
option docs; keep it consistent with the pages. - Other doc pages are plain markdown; their code samples are not
compiled or checked. - **Markdown width.** Every markdown file (the pages, `README.md`, `CHANGELOG.md`, this file) keeps
its lines at most 120 characters. Tables, fenced code and links that cannot be broken (the README badges) are exempt.
After editing a paragraph, reflow the whole paragraph rather than leaving one short line. A list item's continuation
lines are indented to its text. - **Tables** are for short cells: a table row should stay near the page width. When a
cell needs a sentence, use a list instead (see the precedence list on the `selector-chain` page). - **Building the
site**: first `sbt copyApiDocsToSite` from the root (stages the scaladoc), then `sbt --no-global site` from
`dixtra-microsite/`. Use `site`, not `laikaSite`, which drops the copied scaladoc. `--no-global` avoids global sbt
settings meant for the root build. To start over use `sbt clean`, not a hand-deleted `target/docs` (Laika caches its
render). Output lands in `dixtra-microsite/target/docs/site`. - Internal links and anchors are validated by `site`; a
broken one fails the build. - Theme and layout live in `dixtra-microsite/build.sbt`; page order comes from the
`directory.conf` files next to the pages. - Install snippets carry the published version literally (Laika does not
substitute inside code blocks). The workflow names it: on a tag it rewrites the previous version - the fallback of
`DocsVersion` in `dixtra-microsite/build.sbt` - to the tag version and exports `DIXTRA_DOCS_VERSION`, so no page is
bumped by hand. On any other ref it publishes the fallback as it stands. That fallback is the latest published release:
the microsite never names a version that does not resolve yet, so it is bumped only when a release ships. - The
`README.md` install snippet names no version: it points at the Maven Central badge, which already shows the latest
release. Only the microsite pages and `DocsVersion` carry a literal. - The microsite sub-build's
`project/build.properties` and `project/plugins.sbt` must stay tracked, or it cannot load from a clean checkout. - The
README stays lean; the microsite is the detailed version.

## The VS Code extension

- `dixtra-vscode/CHANGELOG.md` records the history of the extension alone: what changes for someone who installs it (the
bundled dixtra version, its settings, its commands, its packaging). It never repeats the formatter's entries; a release
that only follows dixtra carries the single entry `Updated the bundled dixtra to <version>`. - Entries follow the Common
Changelog shape of the root `CHANGELOG.md`: a `## vX.Y.Z (date)` heading, then `### Changed`, `### Added`, `### Fixed`
when not empty, one imperative line per change, at most 120 characters. - `dixtra-vscode/README.md` carries a `##
Changelog` section with the four most recent releases, newest first, generated from that file between `<!--
changelog:start -->` and `<!-- changelog:end -->`. Never edit that block by hand: `sbt dixtraVsCode/vscodePackage`
rewrites it from the changelog before packaging. - A package exists only when every executable it bundles is there and
current: the packaging fails, naming the file, when an executable of `dist/` is missing or does not carry the version of
the build. A platform's package is built on that platform (or in the release workflow); the package of every platform
needs all three. - A release adds its section to the changelog before the version is bumped, and the version of the
heading is the version of the build.

## Non-obvious failure modes

- **GraalVM major version must match** between the agent that generates `reachability-metadata.json` and the image
builder (see `project/NativeImage.scala`). A mismatch drops the embedded resources and every config load fails at
runtime. - **`publishLocal` with a non-SNAPSHOT version** will not overwrite an existing `ivy.xml`; remove
`~/.ivy2/local/com.colofabrix.scala/<version>` before republishing. - **Microsite publishing** is done only when the
`gh-pages` branch head has moved to a new commit; the workflow step status alone does not prove it. - **GitHub Actions
`if:` expressions** use single-quoted string literals; a double-quoted literal invalidates the whole workflow file.

## Versioning and changelog

- Versions follow [Semantic Versioning 2.0.0](https://semver.org/); pre-releases use semver identifiers (`1.0.0-RC1`,
`1.0.0-RC2`, …). - `CHANGELOG.md` follows [Common Changelog](https://common-changelog.org/): the current release is `##
vX.Y.Z (Unreleased)`, and a release renames it to `## vX.Y.Z (date)`. Released sections are never rewritten. - Inside a
release, entries go under `### Changed`, `### Added`, `### Removed` and `### Fixed`, in that order, leaving out an empty
group. - One entry per user-facing change, on a single line of at most 120 characters. Start it with an imperative verb
(`Add`, `Rename`, `Fix`, …) and say what changed for users, not how or why: no internals, no
explanations, no examples.
- A change that breaks existing configuration keys, CLI arguments, sbt tasks, or another part of the user interface
starts with `**Breaking:**` and goes first in its group. A rename says both names (``Rename `a` to `b` ``). - Changing
something not yet released edits its existing entry rather than adding a new one. Renaming or reworking an unreleased
setting is not breaking, and the entry names only the final form.

## Code style

- Favour a pure FP approach: cats and cats-effect over OOP. - Split long expressions into named intermediate `val`s
rather than one long line or nested expression. - When destructuring a tuple, using tupled syntax or calling the same
function twice, bind each result to its own descriptively named `val`. - Minimal comments: explain non-obvious decisions
only; good naming does the rest. - Keep files under about 300 lines and functions under about 50. When a file grows past
that, split it into smaller modules by responsibility rather than letting it keep growing. - Spec files follow the files
they test: `Foo.scala` is tested by `FooSpec.scala`, in the same package under `src/test`. - Tests: compare whole
expected values, never a single field of an ADT. Structure each test as input vals → expected val →
call → assertion,
with no comments. - Pureconfig maps CamelCase to kebab-case splitting at letter/digit boundaries; when a `Config` field
would mis-map, override it in `ConfigInstances` (see `compat213`).
