# ADR-0003: SemVer 2.0.0 with Common Changelog; a pushed tag is a publication

Status: Accepted

## Context

dixtra is published to Maven Central and consumed as a library, an sbt plugin, a native binary and a VS
Code extension. Version numbers and the changelog are the contract with those consumers, and releases must
not happen by accident.

## Decision

Versions follow Semantic Versioning 2.0.0 with semver pre-release identifiers; `CHANGELOG.md` follows
Common Changelog. A pushed `v*` tag is the release trigger and counts as a public publication - no tag is
created or pushed unless the user names the exact version and explicitly asks for the release; a release
that seems warranted stops at a proposal.

## Consequences

- Tagging equals publishing; the exact changelog shape and section rules are owned by the design page.
- Consumers can rely on semver for the library, plugin, binary and extension alike.

## See also

- Design page: ../design/decisions.md (Versioning and release)
