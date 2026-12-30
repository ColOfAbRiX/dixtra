# ADR-0009: Style invariants hold across the codebase

Status: Accepted

## Context

Dixtra is a formatter, and its own sources are formatted by itself (`SelfFormatSpec`). If the codebase's
conventions drift, the formatter's reference behaviour and its tests drift with them.

## Decision

Pure FP over OOP (cats, cats-effect); named intermediate `val`s over dense expressions; descriptive
binding names when destructuring; minimal comments; files under about 300 lines and functions under about
50; specs mirror the files they test (`Foo.scala` → `FooSpec.scala`); tests compare whole expected values
in the input → expected → call → assertion shape. New code follows these; code touching a violation
returns it to the invariant in the same pass.

## Consequences

- The source reads uniformly and the self-format spec stays meaningful.
- Review rejects dense one-liners and OOP-style helpers before they become the new precedent.

## See also

- Design page: ../design/decisions.md (Style invariants)
