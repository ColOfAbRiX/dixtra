# Architecture Decision Records

One decision per file, numbered, with a status. An ADR records *that* a decision was taken, its status over
time, and its consequences; the full reasoning, rejected alternatives and invariants live on the matching
[design page](../design/README.md), which every ADR links to. An ADR never restates a page's policy details -
that duplication is how a record drifts from the truth (ADR-0001 was caught inverted against its own page
during the first adversary review). When record and page would disagree, the design page is corrected first.

## When to write one

- Each design area and each cross-cutting decision cluster carries an ADR: its status must outlive its
  page bullet and can be superseded, reversed or deprecated. That covers modules, config loading,
  settings pipeline, compat213, packaging, the docs site, versioning and release, behaviour contract,
  style invariants and scope discipline.
- A refinement that only adds detail to an existing decision stays a bullet on its page; a new policy,
  boundary or invariant gets a new record.
- A reversed or superseded ADR is never deleted: mark it superseded and link the replacement. The page's
  own procedure (`docs/design/README.md`, "Keeping these pages current") names updating the matching ADR
  as part of the same pass.

## Format

```markdown
# ADR-NNNN: Title

Status: Accepted | Superseded by ADR-MMMM | Deprecated

## Context

What problem or constraint the decision responds to, in a few sentences.

## Decision

What was chosen, stated affirmatively.

## Consequences

What this makes easier, harder, or forbids - including rejected alternatives, briefly.

## See also

- Design page: ../design/<page>.md (full reasoning)
```

Lines follow the repository-wide 120-character markdown limit.

## Index

| ADR | Decision |
| --- | --- |
| [0001](0001-scala-213-output-compatibility.md) | Scala 2.13 output compatibility via keep-based brace policies |
| [0002](0002-graalvm-native-image-cli.md) | GraalVM native image as the CLI distribution |
| [0003](0003-semver-and-common-changelog.md) | SemVer 2.0.0 with Common Changelog; a pushed tag is a publication |
| [0004](0004-per-file-config-discovery.md) | Per-file configuration discovery with path-overrides |
| [0005](0005-one-way-module-dependencies.md) | One-way module dependencies with an I/O-free core |
| [0006](0006-setting-crosses-every-layer.md) | A setting crosses every layer in one pass |
| [0007](0007-docs-site-separate-build.md) | Docs site as a separate build with generated, checked reference pages |
| [0008](0008-test-suite-is-behaviour-contract.md) | The committed test suite is the behaviour contract |
| [0009](0009-style-invariants.md) | Style invariants hold across the codebase |
| [0010](0010-scope-discipline.md) | Scope discipline: user-visible changes land complete, consumers stay read-only |
