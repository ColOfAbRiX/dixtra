# Configuration (cross-cutting)

<!-- Status: existing. Prose contract: architecture-level description - no class-as-subject narration. -->

Read this page before changing configuration resolution, `.dixtra.conf` discovery, overrides or the schema.

## Purpose

Configuration resolution decides how every file is formatted. It exists as one concern because the command line, the sbt
plugin and the embedded library must all behave identically, and because settings can differ per directory in a large
project.

## Inputs

`reference.conf` defaults bundled with dixtra, `.dixtra.conf` files found on disk, `--config-path` and
`--config-override` from the command line, and `path-overrides` inside a configuration file.

## Processing

For each file:

1. **Defaults.** `reference.conf` provides every setting with its default. 2. **Nearest config.** Walking up from the
file's directory, the first `.dixtra.conf` overrides the defaults. Only the nearest file is used -
  nested configurations
are not combined. 3. **Command-line overrides.** `--config-path` replaces discovery entirely for all files;
`--config-override` applies HOCON text over the resolved configuration. Both cannot be given together. 4. **Path
overrides.** A configuration file's `path-overrides` apply extra settings to files matching globs relative to the config
file's directory. 5. **Schema.** Every configuration declares `config-version` (semantic version 1.0.0). Missing reads
as current; a newer major version is rejected; a newer minor version reads with a warning to update dixtra; a newer
patch version reads silently. Unknown keys are dropped with a warning.

## Outputs

One `LoadedConfig` per configuration: the merged settings, its warnings, and the globs of its path-overrides. Invalid
configurations fail validation with named errors and do not format their files.

## Failure modes

- `--config-path` and `--config-override` together are rejected at the command line. - An unreadable or invalid
`.dixtra.conf` fails the files that use it, naming the file. - A newer major `config-version` rejects the configuration.
- Unknown keys drop with a warning - configuration is forward tolerant, not forward strict.

## Invariants

- Every entry point resolves configuration identically: nearest `.dixtra.conf`, defaults, overrides last. - One loaded
configuration can serve many files; each file keeps its own path-overrides. - Schema evolution is one-directional: older
dixtra rejects newer major versions, tolerates newer minor/patch.

## How to verify

- Run the config specs in `dixtra-cli` (`sbt test`), plus `ConfigInvariantSpec` for setting values.
- `sbt dixtraCheckAll` exercises resolution through the CLI.
