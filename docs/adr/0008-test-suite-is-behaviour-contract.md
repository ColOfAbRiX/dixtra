# ADR-0008: The committed test suite is the behaviour contract

Status: Accepted

## Context

A formatter's observable behaviour is its entire product. Without an agreed source of truth for what the
output *should* be, expected values drift toward whatever the code happens to do.

## Decision

The committed test suite — golden fixtures under `dixtra-cli/src/test/resources/golden` and
`SelfFormatSpec` (dixtra formatting its own sources) — is the behaviour contract. Failing tests are fixed
in production code or the default configuration, never by editing expected values; a genuinely outdated
expectation is reported first and rewritten only on approval. Decisions about a construct's formatting
are confirmed empirically (AST dump or a one-construct probe), never by intuition about syntax.

## Consequences

- Refactors are safe: the contract is executable and reviewed in the same repository.
- An "obvious" behaviour change requires an explicit contract change, not a silent fixture edit.

## See also

- Design page: ../design/decisions.md (Behaviour contract)
