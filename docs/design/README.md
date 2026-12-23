# Design

The architecture of dixtra and the reasoning behind it. The code shows *what* is there; these pages record *why*,
which decisions were rejected, and which invariants must not drift. Operational instructions (how to build, test,
release) stay in [AGENTS.md](../../AGENTS.md); this directory is about design.

| Page | Contents |
|------|----------|
| [modules.md](modules.md) | Module map, dependency rules, why the core has no I/O |
| [settings-pipeline.md](settings-pipeline.md) | How a setting crosses core, CLI config, tests and docs |
| [config-loading.md](config-loading.md) | Per-file configuration discovery, `path-overrides`, overrides |
| [compat213.md](compat213.md) | Scala 2.13 output compatibility and its brace policy |
| [packaging.md](packaging.md) | GraalVM native image, VS Code extension, artifact freshness |
| [docs-site.md](docs-site.md) | Microsite build, generated reference pages, docfx checks |

## Keeping these pages current

A change that alters a cross-module contract or resolves a design question updates the matching page in the same
pass, as a bullet under the page's `## Decisions` (or a new entry in [decisions.md](decisions.md) when no page
fits). Do not let a page restate what the code already shows: record the constraint, the reason and the rejected
alternative, and link to the code for the rest.
