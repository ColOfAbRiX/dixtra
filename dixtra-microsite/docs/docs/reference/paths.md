
# Paths

The files to format inside the directories given to Dixtra.

The patterns are globs relative to the directory of the configuration file that declares them, as those of [`path-overrides`](path-overrides.md), or to the working directory for `--config-override` and without a configuration file. They use `/` between directories: `*` matches within a directory name, `**` across directories, `?` matches one character.

The same configuration selects the same files whether Dixtra is given the directory of the configuration or a directory below it, as the sbt plugin does with `src/main/scala`: `paths.excluded = ["src/main/scala/generated/**"]` skips the same files both ways. A file outside the directory of the configuration is matched by its path relative to the directory being formatted.

A file is formatted when it matches a `paths.included` pattern and neither it nor a directory above it matches a `paths.excluded` pattern. 

The hidden directories (`.git`, `.metals`, ...) and the `target` directories are always skipped.

A file given explicitly, as with `dixtra format $(git diff --name-only)` or `dixtraFormatOnly`, is selected the same way, its path relative to the directory of its configuration file. One given explicitly outside that directory is always formatted.

## `paths.included`

**Default:** `["**"]`.

The files to format.

## `paths.excluded`

**Default:** `[]`.

The files and the directories to skip among the included ones.

Both hold lists of globs:

```conf
paths {
  included = ["src/**"]
  excluded = ["**/generated/**", "legacy/*.scala"]
}
```

With that configuration, only the files below `src` are formatted, and the directories named `generated` and the Scala files directly in `legacy` are skipped.
