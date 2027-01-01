# ADR-0002: GraalVM native image as the CLI distribution

Status: Accepted

## Context

dixtra runs inside developer workflows - terminals, CI jobs, editor extensions - where a JVM startup and a
dependency cache are friction. The CLI had to ship as a single self-contained executable without giving up
the sbt build or JVM testing of the same code.

## Decision

The `dixtraCli` module builds as a GraalVM native image (`sbt dixtraCli/nativeImage`, see
`project/NativeImage.scala`), while remaining ordinary JVM code for tests, the sbt plugin and library
consumers. The sbt plugin loads `dixtra-cli` at task run time in its own classloader rather than shelling
out.

## Consequences

- The executable users run is `dixtra` with the `format`, `check` and `validate` subcommands.
- Packaging requirements and failure modes are owned by the design page, not restated here.

## See also

- Design page: ../design/packaging.md (full reasoning)
