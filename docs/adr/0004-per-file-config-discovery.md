# ADR-0004: Nearest-file configuration discovery with path-overrides

Status: Accepted

## Context

A formatter's settings differ per repository, per subdirectory and per file type. The config mechanism had
to support repo-wide defaults, path-based overrides and explicit selection without a global daemon or a
stale cache.

## Decision

For each file to format, the CLI discovers the **nearest** `.dixtra.conf` along its path (not a merge of
every config on the path), combined with `path-overrides`. `--config-path` and `--config-override` are
explicit alternatives and are mutually exclusive with each other and with discovery. Config-file
discovery lives entirely in the CLI front-end; the core receives an already-resolved `Config` and
enforces policies in `Config.effective`. The sbt front-end runs the CLI's `Embedded.run`, so it shares
the same discovery.

## Consequences

- Settings are local, versionable and reviewable inside each repository.
- The discovery order, override precedence and examples are owned by the design page, not restated here.

## See also

- Design page: ../design/config-loading.md (full reasoning)
