# ADR-0001: Scala 2.13 output compatibility through forced braces with targeted keeps

Status: Accepted

## Context

Scala 2.13 has no significant-indentation syntax, so output written in dixtra's Scala 3 style must be
rewritten to be accepted by a 2.13 compiler. A `compat213` switch had to pick the policy without churning
constructs that 2.13 already accepts braceless.

## Decision

`compat213 = true` forces braces on every construct except `package` and `case-body`, which keep their
form (a `package object` still gets forced braces). The policy resolves centrally in `Config.effective`
and is applied inside `Dixtra.format`, so the CLI, the sbt plugin and library callers get it from one
place.

## Consequences

- One switch covers every front-end; no per-surface compatibility drift.
- The full enforced values and their rationale are owned by the design page, not restated here.

## See also

- Design page: ../design/compat213.md (full reasoning)
