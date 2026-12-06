# The command line

The command line is `dixtra`. It formats the files and the directories you give it, with the same formatter and the same configuration as the sbt plugin. Each subcommand matches a group of sbt tasks:

```text
dixtra format   [--config-override <hocon> | --config-path <file>]
                [--max-column <n>] [--changed-since <ref>] [--quiet] <path>...
dixtra check    [--config-override <hocon> | --config-path <file>]
                [--max-column <n>] [--changed-since <ref>] [--quiet] <path>...
dixtra validate [--config-path <file>] <path>...
dixtra --version
dixtra --help
```

| Subcommand        | What it does                                                              | sbt tasks         |
| ----------------- | ------------------------------------------------------------------------- | ----------------- |
| `dixtra format`   | Formats the files in place                                                | `dixtraFormat*`   |
| `dixtra check`    | Reports the files that are not formatted, without writing them            | `dixtraCheck*`    |
| `dixtra validate` | Validates the configurations of the paths, formatting nothing             | `dixtraValidate`  |

## Options

| Option                       | Subcommands          | What it does                                                                   |
| ---------------------------- | -------------------- | ------------------------------------------------------------------------------ |
| `<path>...`                  | all                  | Files and directories to work on. At least one is required                     |
| `--config-path <file>`       | all                  | The configuration file to use, instead of the nearest `.dixtra.conf`           |
| `--config-override <hocon>`  | `format`, `check`    | Settings, as HOCON text, over the configuration of each file                   |
| `--max-column <n>`, `-w <n>` | `format`, `check`    | The longest a line can be, over every `max-column` of the configuration        |
| `--changed-since <ref>`      | `format`, `check`    | Only the files changed since a git ref                                         |
| `--quiet`, `-q`              | `format`, `check`    | List only the files that change or fail, not the unchanged ones                |
| `--version`, `-v`            |                      | Print the version                                                              |
| `--help`                     | all                  | Print the usage, of the command line or of a subcommand                        |

An option given to a subcommand that does not take it is rejected, and so is `--config-override` given with `--config-path`: write the overriding settings in the configuration file instead.

Each file is formatted with the nearest `.dixtra.conf` in its directory or in a directory above it, so a `.dixtra.conf` in a subdirectory of a directory given applies to the files below it. A file is formatted only when the [`paths`](reference/paths.md) of its configuration select it, also when it is given explicitly.

`dixtra validate` validates the `.dixtra.conf` files under each path, and the one at or above each path that formatting it would use, each of them once.

## Exit codes

| Code | When                                                                                    |
| ---- | --------------------------------------------------------------------------------------- |
| 0    | Success: everything was formatted or already formatted, or every configuration is valid |
| 1    | `dixtra check` found files that would be reformatted                                    |
| 2    | The command line is invalid: an unknown subcommand or option, or an invalid value       |
| 3    | A failure: a file could not be parsed or formatted, or a configuration is invalid       |

A run that both finds files to reformat and fails exits with 3.

## Examples

Format the sources of a project:

```shell
dixtra format src
```

Check that the sources are formatted, and fail when they are not:

```shell
dixtra check src
```

Validate every configuration of a project without formatting anything, reporting the problems of all of them:

```shell
dixtra validate .
```

Format only the files that changed since a branch:

```shell
dixtra format --changed-since origin/main src
```

Format the files git reports as changed; the ones the configuration excludes are left alone:

```shell
dixtra format $(git diff --name-only)
```

Format with some settings changed over the configuration on the disk:

```shell
dixtra format --config-override "max-column = 80, braces.style = allman" src
```

Format the build files of an sbt project:

```shell
dixtra format build.sbt project
```
