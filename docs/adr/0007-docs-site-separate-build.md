# ADR-0007: Documentation site as a separate build with generated, checked reference pages

Status: Accepted

## Context

Setting documentation must match real formatter output, and the site must not couple the main build's
sbt version or release cadence to a docs toolchain.

## Decision

The microsite is a separate sbt 1.x build under `dixtra-microsite/`, not aggregated by the root build.
Reference pages are generated from real formatter output and verified by the docfx suite (regeneration
behind `DIXTRA_DOCS_WRITE=true`); `site`, not `laikaSite`, is the build command so the staged scaladoc is
kept. Install snippets carry the published version via the workflow-exported `DIXTRA_DOCS_VERSION`, never
by hand-bumping pages.

## Consequences

- Docs cannot drift from behaviour without the docfx suite failing — but a deviating heading is skipped
  silently, so green must be confirmed to have listed the page's subsections.
- The site's sbt version and plugins are maintained independently of the root build.

## See also

- Design page: ../design/docs-site.md (full reasoning)
