---
name: Component versioning
description: Check the version of each dixtra component (core, cli, sbt, configuration, vscode), determine the changes since the last release, propose a semver bump per component, ask the user, and update every version reference in the repository.
---

# Component versioning

Version the five components of dixtra independently: `core`, `cli`, `sbt`,
`configuration`, `vscode`. Follow the four phases in order and stop at the ask
phase until the user approves or edits the proposal.

## Components and their references

Every place where a component's version is written, to read it first and to
rewrite it after approval.

| Component       | Current version | References                                                                                                                                                                                                                                                                                                                                                                                     |
| --------------- | --------------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `core`          | release version | `build.sbt`: `ThisBuild / version` (kept equal to core) and `dixtraCore / version`; docs: `dixtra-microsite/docs/docs/library.md` (dixtra-core snippet), `dixtra-microsite/docs/docs/usage.md` (dixtra-core snippet)                                                                                                                                                                           |
| `cli`           | release version | `build.sbt`: `dixtraCli / version`                                                                                                                                                                                                                                                                                                                                                             |
| `sbt`           | release version | `build.sbt`: `sbtDixtra / version`; `project/plugins.sbt`; `README.md`; `dixtra-microsite/docs/docs/usage.md` (addSbtPlugin snippet); `DocsVersion` in `dixtra-microsite/build.sbt`                                                                                                                                                                                                            |
| `configuration` | config version  | `ConfigCli.scala`: `configVersion` + its scaladoc and the example in the object comment; `dixtra-cli/src/main/resources/reference.conf`: `config-version` line + the "current version" comment above it; `.dixtra.conf`; `build.sbt` (the native-image scratch `.dixtra.conf`); `dixtra-microsite/docs/docs/configuration.md` (the example and the `config-version` row of the settings table) |
| `vscode`        | release version | `build.sbt`: `dixtraVsCode / version`; `dixtra-vscode/package.json`; `dixtra-vscode/package-lock.json` (both top-level `version` fields)                                                                                                                                                                                                                                                       |

`AGENTS.md` mentions the fixed release version once (the `publishLocal` failure
mode): update that literal too when the release version changes.

Never rewrite: `CHANGELOG.md` headings of past releases, dependency versions
inside `dixtra-vscode/package-lock.json`, example versions inside tests that are
not the current version (`ConfigCliSpec`, `PathOverridesSpec`).

## Dependency graph

A change in a component forces a release of every component downstream of it,
even when the downstream code itself did not change:

```
core ─────────┐
configuration ┼─→ cli ─→ sbt
              │      └─→ vscode
```

- `core → cli` (cli depends on core), `configuration → cli` (the schema is read
  by cli), `cli → sbt` and `cli → vscode` (the plugin pins the cli version it was
  built with, so a new cli reaches plugin users only through a plugin release;
  the extension bundles the native cli executable).
- `sbt` and `vscode` are leaves: their changes force nothing else.
- A change in `core` or `configuration` therefore reaches `cli`, `sbt` and
  `vscode`, but `core` never forces a `configuration` bump: the schema version
  moves only when the configuration schema itself changes.

## Phases

### 1. Read current versions

Extract the version of each component from the table above. The release version
is a semver (currently `1.0.0-RC1`); the configuration version is its own
semver (currently `1.0.0`).

### 2. Determine the changes since the last release

- Last release: the newest version tag, `git tag --list 'v*' --sort=-version:refname | head -1`.
- Changes: `git log <tag>..HEAD --oneline` and `git diff <tag>..HEAD --name-only`,
  plus uncommitted files from `git status --porcelain`.
- Map every changed path to a component:
  - `dixtra-core/` → `core`
  - `dixtra-cli/` → `cli`; additionally `configuration` when the change touches
    the schema: `ConfigCli.configVersion`, `ConfigSchema.scala`, `reference.conf`
    defaults, the `config-version` handling, or the configuration docs
  - `dixtra-sbt/` → `sbt`
  - `dixtra-vscode/` → `vscode`
  - everything else (`build.sbt`, `project/`, `.github/`, docs other than the
    configuration page, README) → no component on its own; it rides along with
    the components it documents or builds
- A component with no changed path of its own and no upstream change does not
  get a bump: say so explicitly in the proposal.

### 3. Classify and propagate

For each component that changed, pick the semver level from its own changes:

- **revision** (e.g. `1.0.0` → `1.0.1`): bug fixes, no new surface
- **minor** (`1.0.0` → `1.1.0`): new features, new settings, anything additive
- **major** (`1.0.0` → `2.0.0`): breaking changes — removed or renamed settings,
  an incompatible `config-version` schema, a changed default that alters output

Then propagate: every downstream component gets a release whose level is the
**max** of its own level and the level forced by its upstreams (no upstream →
no forced level).

Pre-release suffix: compute the bump on the base version, then offer the user,
in the proposal, the choices that fit — drop the suffix (final `1.1.0`), continue
the RC sequence (`1.1.0-RC1` / `1.0.0-RC2`), or keep the current version for a
component that needs no bump.

### 4. Ask, then update

- Present one table: component, current version, proposed version, reason
  (own change summary + upstream driver), plus the suffix options. Wait for the
  user's approval or corrections before editing anything.
- On approval, rewrite every reference from the table in "Components and their
  references". Keep formatting, alignment and quoting of each file untouched;
  change only the version literals. For `package-lock.json` edit only the two
  top-level `version` fields.
- `DocsVersion` and the three doc snippets (`usage.md` addSbtPlugin + dixtra-core,
  `library.md` dixtra-core) move together as `AGENTS.md` requires: `DocsVersion`
  follows the `sbt` version, each snippet follows its own component — the strings
  only coincide while the component versions are equal.

### 5. Verify

- `grep` the repository for each old version: the only allowed leftovers are
  `CHANGELOG.md` history headings, dependency versions in `package-lock.json`
  and the example strings inside tests.
- Run the test suite and report the real result: `sbt --client --color=false --supershell=false --batch test`.
- Do not commit, push or publish: commits happen only on the user's explicit
  request, publishing is left to CI.
