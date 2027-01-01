# ADR-0005: One-way module dependencies with an I/O-free core

Status: Accepted

## Context

The build has six modules. Without a dependency rule, convenience imports would let the formatter core
grow file system or config concerns, and every front-end would re-implement parts of the pipeline.

## Decision

Front-ends (`cli`, `sbt`, `vscode`, `bench`) depend on `core`, never the reverse, and `core` stays free
of I/O: it receives sources and a resolved `Config` and returns results. The sbt plugin additionally does
not depend on dixtra at build time - it loads `dixtra-cli` at task run time in its own classloader.

## Consequences

- The core is testable as a pure function and reusable by every front-end.
- I/O (files, config discovery, reports) lives in the CLI, which the sbt plugin embeds at runtime.
- A new front-end reuses the core instead of forking behaviour; a proposed core→front-end import is a
  violation of this record.

## See also

- Design page: ../design/modules.md (full reasoning)
