# Configuration loading

## Discovery is per file

`ConfigCli.byNearest` walks up from each formatted file's directory to the filesystem root and takes the
nearest `.dixtra.conf`. A config in a subdirectory applies to the files below it. Each directory is looked up
once, each config file loaded once, and files are grouped by their config so one load serves many files.

## Overrides

- `--config-path` selects one config file for the whole run; together with `--config-override` it is rejected.
- `--config-override` (HOCON fragment) applies over each loaded config file; its `path-overrides` are ignored
  with a warning, since they have no base directory to resolve against.
- Of two disagreeing `path-overrides` globs, the more specific wins instead of failing the file.
- Files passed explicitly that `paths` excludes are skipped, including in `dixtraFormatOnly`.
- `compat213` rewrites the effective configuration (see [compat213.md](compat213.md)); the rewrite warns about
  every setting it overrides.

## Decisions

- **Nearest-config-per-file, not one config per run.** Monorepos format different subtrees under different
  rules (`path-overrides` is the coarse tool, nearest config the structural one). Rejected: a single run-level
  config with glob overrides only; it forced every subtree difference into glob lists and made the config file
  location meaningless.
- **The CLI owns all config-file concerns** (`cli/config/`: `ConfigCli`, `ConfigLoading`, `ConfigSchema`,
  `ConfigAliases`, `LoadedConfig`); `dixtra-core` sees only a `Config` value. Rejected: config discovery in
  core; it would add I/O to the pure formatter (see [modules.md](modules.md)).
- **`--config-override` applies over each file's config**, not as a final global layer, so `check` and
  `format` agree on what a file's effective configuration is regardless of which config file it came from.
  Rejected: applying the override once after merging; with several nearest configs the merge order was
  ambiguous and files formatted under `--config-override` could differ from `check`.
- **Aliases live in `references.aliases.conf`** as data, not as reader special cases, so renaming a key keeps
  old configs working with one line and one test.
