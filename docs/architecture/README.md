# Architecture tooling

Two committed layers keep dixtra's architecture described and drawn.
The checks are manual - no CI step or sbt task runs
them yet; they run when an agent or a contributor follows the triggers below. Command names here are
environment-neutral; how binaries are invoked (native install, war, container) is machine-specific and lives in your
environment's tooling notes, not in this repo.

- **Visual** - source: `workspace.dsl` (this directory). Update when a module-facing part, external
  system, data store,
flow or deployment node is added, removed or re-wired. Commands: `structurizr validate -workspace
docs/architecture/workspace.dsl`, then `structurizr export -workspace docs/architecture/workspace.dsl -format mermaid
-output docs/architecture/export` and `structurizr export -workspace docs/architecture/workspace.dsl -format static
-output docs/architecture/export/static`. Verify: `validate` exits 0 and both exports are regenerated. - **Design
decisions** - source: `../design/` pages (reasoning) and `../adr/` (per-decision records). Update when a decision is
made, reversed or superseded. Verify: record and page agree.

## Scope: what each layer covers

- **Structurizr** shows the structural picture: the system context (Developer; external systems git, artifact
repository, sbt 2, VS Code, GraalVM native-image), all four application containers - `dixtra-core`, `dixtra-cli`,
`sbt-dixtra`, VS Code extension - and the data stores (Scala sources, config files, CLI result cache, sbt cache). Each
container has a component view; a dynamic view covers each runtime flow (CLI, format pipeline, sbt task, Format
Document); two deployment views cover the developer workstation and the release pipeline. Every relationship carries a
purpose and, where it crosses a process/store boundary, a technology. It is hand-maintained; the sync triggers live in
`AGENTS.md`. - **ADRs** in `../adr/` are thin one-decision records with a status; `../design/` pages keep the reasoning
and are linked from each ADR. A record never restates a page's policy details.

## Dependency rules

- `dixtraCore` is the formatter implementation: no I/O and no dependency on another module.
- `dixtraCli` and `dixtraBench` depend on `dixtraCore` (`build.sbt`); no module depends on a front-end.
- `sbtDixtra` loads the `dixtra-cli` jars at task run time in its own classloader - no build-time dependency on
  `dixtraCore`.
- `dixtraVsCode` spawns the `dixtra` executable; it does not import dixtra.
- `dixtra-microsite` is a separate sbt 1.x build.

Enforced by: review only - the module edges are set in `build.sbt` (see ADR 0005); no automated boundary check exists.

## Files

- `workspace.dsl` - the only hand-edited file here. Twelve views: systemContext, container, component views of
`dixtra-core`, `dixtra-cli`, `sbt-dixtra` and the VS Code extension, four dynamic views and two deployment views. -
`export/*.mmd` - **generated, gitignored, never hand-edited.** Regenerate with the export commands above; the DSL is the
truth, missing outputs are not a problem. - `export/static/index.html` - generated self-contained viewer for the same
model (open in a browser).

## Coverage table (the no-miss invariant)

Every project item has exactly one status: modelled as an element, narrated in a page, or excluded by a named rule.
Items = modelled + narrated + excluded must reconcile.

### Modelled (C4)

| Item | Status | Where |
|------|--------|-------|
| dixtra-core | modelled as container `dixtra-core` | container view |
| dixtra-core formatter pipeline | modelled as component `Format pipeline` | Component-001 (core) |
| dixtra-core Config settings | modelled as component `Config` | Component-001 (core) |
| dixtra-core model policies | modelled as component `Model policies` | Component-001 (core) |
| dixtra-core parser and dialect | modelled as component `Parser and dialect` | Component-001 (core) |
| dixtra-core render orchestrator | modelled as component `Render orchestrator` + subcomponents | Component-001 (core) |
| dixtra-core normalize facade | modelled as component `Normalize facade` + passes | Component-001 (core) |
| dixtra-core equivalence | modelled as component `Equivalence` | Component-001 (core) |
| dixtra-core Doc IR | modelled as component `Doc IR` | Component-001 (core) |
| dixtra-core source edit helpers | modelled as component `Source edit helpers` | Component-001 (core) |
| dixtra-cli | modelled as container `dixtra-cli` | container view |
| dixtra-cli Main entry | modelled as component `Main entry` | Component-002 (cli) |
| dixtra-cli config loading | modelled as component `Config loading` | Component-002 (cli) |
| dixtra-cli format engine | modelled as component `Format engine` | Component-002 (cli) |
| dixtra-cli result cache | modelled as component `Result cache` | Component-002 (cli) |
| dixtra-cli files and git | modelled as component `Files and git` | Component-002 (cli) |
| dixtra-cli reports and exit codes | modelled as component `Reports and exit codes` | Component-002 (cli) |
| dixtra-cli Embedded entry | modelled as component `Embedded entry` | Component-002 (cli) |
| sbt-dixtra plugin | modelled as container `sbt-dixtra plugin` | container view |
| sbt-dixtra plugin tasks | modelled as component `Plugin tasks` | Component-003 (sbt) |
| sbt-dixtra artifact resolver | modelled as component `Artifact resolver` | Component-003 (sbt) |
| sbt-dixtra reflective invoker | modelled as component `Reflective invoker` | Component-003 (sbt) |
| sbt-dixtra classloader isolation | modelled as component `Classloader isolation` | Component-003 (sbt) |
| sbt-dixtra log bridge | modelled as component `Log bridge` | Component-003 (sbt) |
| sbt-dixtra on-compile hook | modelled as component `On-compile hook` | Component-003 (sbt) |
| sbt-dixtra cache wiring | modelled as component `Cache wiring` | Component-003 (sbt) |
| VS Code extension | modelled as container `dixtra VS Code extension` | container view |
| VS Code extension host | modelled as component `Extension host` | Component-004 (vscode) |
| VS Code formatting provider | modelled as component `Formatting provider` | Component-004 (vscode) |
| VS Code executable resolver | modelled as component `Executable resolver` | Component-004 (vscode) |
| VS Code process runner | modelled as component `Process runner` | Component-004 (vscode) |
| VS Code log channel | modelled as component `Log channel` | Component-004 (vscode) |
| git | external system | SystemContext-001 |
| artifact repository | external system | SystemContext-001 |
| sbt 2 | external system | SystemContext-001 |
| VS Code host | external system | SystemContext-001 |
| GraalVM native-image | external system | SystemContext-001 |
| Scala source files | data store | Container-001 |
| Dixtra config files | data store | Container-001 |
| CLI result cache | data store | Container-001 |
| sbt cache file | data store | Container-001 |
| CLI format flow | dynamic view `cli` | Dynamic-001 |
| core format pipeline | dynamic view `core` | Dynamic-002 |
| sbt dixtraFormat task | dynamic view `sbt` | Dynamic-003 |
| VS Code Format Document | dynamic view `vscode` | Dynamic-004 |
| developer workstation | deployment view `development` | Deployment-001 |
| release pipeline | deployment view `release` | Deployment-002 |

### Narrated

| Item | Status | Where |
|------|--------|-------|
| formatter core processing | narrated in `parts/formatter-core.md` | parts/formatter-core.md |
| CLI command pipeline | narrated in `parts/cli.md` | parts/cli.md |
| configuration resolution | narrated in `parts/config.md` | parts/config.md |
| sbt-dixtra plugin behaviour | narrated in `parts/sbt-plugin.md` | parts/sbt-plugin.md |
| VS Code extension behaviour | narrated in `parts/vscode.md` | parts/vscode.md |
| system story + data flow | narrated in `overview.md` | overview.md |

### Excluded

| Item | Rule | Where recorded |
|------|------|----------------|
| dixtra-bench | traffic generation | this table |
| dixtra-microsite | docs site | this table |

Items = modelled + narrated + excluded reconcile: no item is neither.

## Layout

Tooling docs and files live under `docs/architecture/`; ADRs under `docs/adr/`. `AGENTS.md` stays at the repo root -
agent tools look for it there.
