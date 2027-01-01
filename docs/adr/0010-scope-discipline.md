# ADR-0010: Scope discipline - user-visible changes land complete, consumers stay read-only

Status: Accepted

## Context

Two failure modes recurred: fixing a defect by editing the consumer project that exposes it, and landing a
user-visible default in code while its documentation, tests and changelog lagged behind.

## Decision

A consumer checkout (e.g. `../figlet4s`) is a read-only verification fixture: the defect is fixed in
dixtra's configuration or default behaviour, and the only permitted change there is adding a `.dixtra.conf`.
A change that alters a user-visible default lands complete in one pass: code default, `reference.conf`,
settings-reference page, tests, and changelog entry together.

## Consequences

- Consumer checkouts stay pristine and reproducible as cross-compile validation fixtures.
- A user-visible default is never half-shipped: documentation and changelog move in the same change.

## See also

- Design page: ../design/decisions.md (Scope discipline)
