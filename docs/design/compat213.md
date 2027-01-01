# compat213: output valid in Scala 2.13

`compat213` is a boolean on `Config` that makes the formatted output valid Scala 2.13 as well as Scala 3.

## Why it exists

`dixtra-core` never reads a project's `scalacOptions`: the formatter sees source text and a `Config`, nothing
else. Source-level compatibility therefore has to be declared in `.dixtra.conf`, where `compat213` overrides
the settings that would emit Scala-3-only syntax. Because the setting applies through the normal config
loading (see [config-loading.md](config-loading.md)), `path-overrides` can format part of a tree in compat
mode and the rest in full Scala 3 syntax.

## What it overrides

`Config.effective` rewrites, with a warning per overridden setting:

- `braces.<construct> = force-braces` for every construct except `package` and `case-body`, which stay
  `keep`. A `package` clause stays as written: its header form is the Scala 2 form and needs no braces.
- `braces.single-expr.<construct> = keep` for every construct in `BraceConfig.singleExprConstructs`, so a
  body that is a single expression keeps the braces the author wrote and no others.
- `body.semicolon-statements = keep`, keeping semicolon-separated statements as written.
- `package object` is a separate construct and still gets `force-braces`.

## The brace policy: minimal diff

Scala 2.13 needs braces for a multi-statement body and for the `then` and `do` forms it does not have;
forcing braces is how compat mode removes those forms. But the compatibility fix must not become a mass
rewrite: **never add braces the original code did not have when the result is already valid Scala 2.13**.
Forcing is per construct (the `braces.<construct>` map), not a global style switch.

Scala 3.3.9 under `-source:3.0-migration` does not parse an indented multi-statement body after `=` or `do`
as a block (a body starting with `val` fails with E018; one starting with an expression keeps only its first
line). Braced bodies parse in every source mode - which is why compat mode forces braces for multi-statement
bodies rather than relying on indentation.

## Decisions

- **Compat is config, not compiler-option detection.** Rejected: parsing `scalacOptions` from the build;
  the formatter has no build model, and inferring source level from options is unreliable across sbt, Mill
  and bare files.
- **One boolean, not a per-construct compat matrix.** The rewrite is small enough to state in one place
  (`Config.effective`) and to warn about exhaustively. Rejected: `compat213` values per rule family; users
  who need per-subtree control already have `path-overrides`.
- **Single-expression bodies keep the author's braces** (`braces.single-expr` is `keep` in compat mode).
  Rejected: forcing braces on single-expression bodies too; that rewrites valid Scala 2 into a different
  style for no compatibility gain. Open TODO: extend this to branches consistently
  (`TODO.md`, "Compat213 can avoid enforcing braces for single-expression bodies").
- **`case` bodies keep the author's layout** (`case-body` stays `keep`): the Scala 2 case body is a block
  already, so forcing would only move braces the author placed deliberately.
