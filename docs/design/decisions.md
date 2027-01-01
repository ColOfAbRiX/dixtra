# Decisions

Cross-cutting decisions that fit no single page. Module, config, compat, packaging and docs decisions live
on their pages (see [README.md](README.md)).

## Versioning and release

- **SemVer 2.0.0 with semver pre-releases** (`1.0.0-RC1`, …). `CHANGELOG.md` follows Common Changelog: the
  current release is `## vX.Y.Z (Unreleased)`, a release renames it to `## vX.Y.Z (date)`, and released
  sections are never rewritten. Entries are imperative, user-facing, single-line, at most 120 characters,
  under `### Changed | Added | Removed | Fixed` in that order; a breaking change leads with `**Breaking:**`.
  A change that is not yet released edits its existing entry rather than adding another.
- **A pushed `v*` tag is the release trigger and is a public publication** (GitHub release plus artifacts):
  tagging is publishing, never local bookkeeping. No tag is created or pushed unless the user names the
  exact version and explicitly asks for the release. A release that seems warranted stops at a proposal.

## Behaviour contract

- **The committed test suite is the behaviour contract**, including the golden fixtures under
  `dixtra-cli/src/test/resources/golden` and `SelfFormatSpec` (the project formatted by dixtra itself).
  Failing tests are fixed in the production code or the default configuration, never by editing expected
  values; a genuinely outdated expectation is reported first and rewritten only on approval.
- **Decisions about a construct's formatting are confirmed empirically** - parse or dump the AST node type,
  or run the formatter on a one-construct probe - never by intuition about syntax. An exemption names
  explicitly which construct kinds receive it and why each one.

## Style invariants

- Pure FP over OOP (cats, cats-effect); named intermediate `val`s over dense expressions; descriptive
  binding names when destructuring; minimal comments; files under about 300 lines, functions under about 50;
  specs mirror the files they test (`Foo.scala` → `FooSpec.scala`); tests compare whole expected values in
  the input → expected → call → assertion shape.

## Scope discipline

- A consumer checkout (e.g. `../figlet4s`) is a read-only verification fixture: the defect to fix is
  dixtra's configuration or default behaviour, never the consumer's source. The only permitted change there
  is adding a `.dixtra.conf`.
- Changes land complete in one pass when they alter a user-visible default: code default, `reference.conf`,
  settings-reference page, tests, and changelog entry together.
