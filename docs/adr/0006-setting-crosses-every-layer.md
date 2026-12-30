# ADR-0006: A setting crosses every layer in one pass

Status: Accepted

## Context

A formatter setting is visible in behaviour, in `.dixtra.conf` keys, in tests and in user documentation.
Updating only some of those layers produces silent drift: a documented default the code does not have, or
a test pinning an old value.

## Decision

Adding or changing a setting updates all layers together: the field and policy type plus its default and
implementation in core, the pureconfig reader/writer plus `reference.conf` and alias entries in the CLI
config, the behaviour and invariant specs, the reference page and `docfx` entry, and a changelog bullet.
The same one-pass rule applies to a user-visible default: code default, `reference.conf`, reference page,
tests and changelog land together.

## Consequences

- No setting can ship half-documented or half-tested.
- `Config.effective` remains the single place where policies are enforced for every front-end.

## See also

- Design page: ../design/settings-pipeline.md (full reasoning)
