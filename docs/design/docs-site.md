# Documentation and the docs site

## Two audiences, two places

- **`README.md`** stays lean: what it is, how to install, where the docs are. It names no version; the
  Maven Central badge shows the latest release.
- **`dixtra-microsite/`** is the detailed version: reference pages, guides, and the API docs copied from
  scaladoc. Install snippets carry the published version literally (Laika does not substitute inside code
  blocks), set from the tag by the release workflow via `DIXTRA_DOCS_VERSION`; the fallback of `DocsVersion`
  in `dixtra-microsite/build.sbt` is the latest published release, so the site never names a version that
  does not resolve yet.

## The reference pages are generated and checked

Each setting has a page under `dixtra-microsite/docs/docs/reference/` in a fixed shape:

- a `` ## `group.setting` `` heading with the inline default;
- one shared "Before:" snippet;
- one `` ### `group.setting = value` `` subsection per value.

The docfx suite (`dixtra-core/src/test/scala/com/colofabrix/scala/dixtra/docfx/`) parses exactly that shape
and checks each after-block against real formatter output. Running it with `DIXTRA_DOCS_WRITE=true` (or
`-Ddixtra.docs.write=true`) regenerates the pages instead. Two failure modes are silent and must be kept in
mind: **a deviating heading is skipped and the check passes vacuously**, so confirm the suite listed the
page's subsections before trusting green; and a Scala snippet must parse as a standalone Scala 3 unit (wrap
bare top-level statements in a `def`) — generating the after-block from the formatter does not ground the
before-block.

When two values render identically, the subsection declares it with `<!-- same-output-as: <value> -->` and
the checker verifies the declaration instead of demanding distinct output. If sibling values render
byte-identical examples without such a marker, the generator snippet is not exercising the option: widen the
snippet or report the option as inert.

`reference.conf` also carries user-facing option docs and must stay consistent with the pages. Other doc
pages are plain markdown; their code samples are not compiled or checked.

## Building the site

`sbt copyApiDocsToSite` from the root stages the scaladoc, then `sbt --no-global site` from
`dixtra-microsite/`. Use `site`, not `laikaSite`, which drops the copied scaladoc; `--no-global` avoids
global sbt settings meant for the root build. `sbt clean` restarts the build (Laika caches its render; a
hand-deleted `target/docs` does not). Output lands in `dixtra-microsite/target/docs/site`; internal links
and anchors are validated by `site`. Page order comes from the `directory.conf` files; theme and layout from
`dixtra-microsite/build.sbt`.

## Decisions

- **The microsite stays on a separate sbt 1.x build.** laika-sbt 1.4.0-RC1 (the only sbt 2 artifact,
  `laika-sbt_sbt2_3`) corrupts sbt 2.0.12's build-script compilation: the first load works, then any later
  edit of `build.sbt` or `plugins.sbt` makes every `project/*.scala` definition unreachable, with no recovery
  short of recreating the checkout. Reproduced upstream in a minimal project. The site moves to sbt 2 when
  Laika 1.4.0 final ships. Its `project/build.properties` and `project/plugins.sbt` stay tracked.
- **Reference examples come from the formatter, never from the author.** Hand-reasoned before/after pairs
  contradicted real behaviour (see [settings-pipeline.md](settings-pipeline.md)); the docfx suite is the
  generator *and* the checker, so the page cannot drift from the code.
- **Markdown keeps to 120 columns** (tables, fenced code and unbreakable links exempt; reflow whole
  paragraphs; list continuations indent to the text). Tables hold short cells only — a sentence becomes a
  list item, as on the `selector-chain` precedence list.
- **Publishing is verified on `gh-pages`, not in the log**: the step status alone does not prove it, and sbt
  prints success even when the GitHub tree commit failed with a 422. Treat a publish as done only when the
  branch head has moved.
