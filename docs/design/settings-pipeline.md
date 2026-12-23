# The settings pipeline

A formatter setting crosses six layers. They change together or not at all: a setting that exists in `Config`
but not in `reference.conf` is unreachable from a `.dixtra.conf`, and one documented but untested silently
drifts.

## The layers

1. **Core model**: the field and its policy type in `dixtra-core/.../Config.scala` (types in `model/`), its
   default in `Config.default`, and the render code that implements it.
2. **CLI config**: the pureconfig reader/writer in `ConfigInstances` (`dixtra-cli/.../config/`), the documented
   default in `reference.conf`, and the entry in `references.aliases.conf` when the key has an alias.
3. **Behaviour tests**: a spec under `dixtra-core/.../format` pinning the output of each value.
4. **Config invariants**: the setting's values in `ConfigInvariantSpec` (the effective configuration round-trip
   and override rules).
5. **Config specs**: the parsing cases in `dixtra-cli/.../config`.
6. **Docs**: the reference page (`dixtra-microsite/docs/docs/reference/*.md`), its entry in
   `docfx/ReferenceSettings.scala`, and a `CHANGELOG.md` bullet.

## Naming

Pureconfig maps CamelCase to kebab-case splitting at letter/digit boundaries. A `Config` field that would
mis-map (`compat213`) overrides the mapping in `ConfigInstances`. User-visible names are lowercase kebab-case;
policy values are lowercase words joined by hyphens.

## Decisions

- **Policy values are `always-join | keep | always-break`** (body/guard/chain-head policies). Fit-fallback is
  universal — a joined construct still breaks when it does not fit — so it is never encoded in a value name:
  `join-when-fits` is not a value. Rejected: a fourth value encoding fit behaviour; it doubled the vocabulary
  while describing what every value already does.
- **Settings are flat within their group**, addressed by their full dotted path (`braces.style`); no
  derivation layers or per-construct overrides beyond the maps already in `BraceConfig` and `BodyConfig`.
  Rejected: a generic `overrides` mechanism keyed by construct; the two explicit maps cover the real cases
  and are exhaustively testable.
- **Each documented example must come from running the formatter** on a real snippet (see
  [docs-site.md](docs-site.md)); no hand-authored before/after pairs. Rejected: writing examples from the
  option name; they contradicted real behaviour twice (call sites with two parameter lists, `break-all`
  still joining `)(`).
- **`path-overrides` globs are relative to the config file's own directory**, matching `paths` (see
  [config-loading.md](config-loading.md)).
