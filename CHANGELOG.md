# Changelog

## v1.0.0-RC2 (Unreleased)

* `paths`: match the globs from the directory of the configuration file, as `path-overrides` does, so they select the same files under the sbt plugin
* `body.for-guards`: keep a for guard on one line when it fits
* `dixtra validate` and `dixtraValidate`: validate the configurations, fail on any problem
* **Breaking:** `dixtra format`, `dixtra check`, `dixtra validate`: use subcommands instead of the `--check` and `--validate` flags
* **Breaking:** `--config-override`: rename `--config-string`, and apply it over the configuration of each file instead of replacing it
* **Breaking:** exit with 1 only when `dixtra check` finds files to reformat, 2 for an invalid command line, 3 for a failure
* Format each file with its nearest `.dixtra.conf`, also one in a subdirectory of a directory given
* Skip the files given explicitly that the `paths` of their configuration exclude, also in `dixtraFormatOnly`
* `dixtra validate` and `dixtraValidate`: also validate the configuration that formatting each path uses
* `dixtraCheck*`: name the task that formats the files, and tell a file that cannot be checked apart from an unformatted one
* `selector-chain.field-paths`: how a chain of field selections only breaks
* `selector-chain.known-packages`: the packages that start a chain as its package prefix, instead of the guess
* `compat213`: force the configuration Scala 2.13 needs, and warn when the configuration sets a forced setting to another value
* `selector-chain.capitalised-receiver`: renamed from `object-member`, now `always-join` by default
* `selector-chain.package-prefix`: renamed from `namespace-path`
* `selector-chain.inline-chains`: now `keep` by default
* `alignment.definition-groups`: renamed from `assignment-groups`
* `blank-lines.between-definition-groups`: renamed from `between-alignment-groups`
* `path-overrides`: when two matching globs set a setting differently, the most specific one wins with a warning, instead of failing the file
* Fix `force-end` on `if`, `match`, `for`, `while`, `try` and `new`: the `end` marker is written after a body that spans several lines (of a definition, a case, a lambda, a branch or a loop)
* Fix the parentheses of a multi-line `for` loop turning into braces: they stay while its enumerators fit on one line
* Fix the bodies starting with a comment: an anonymous class (`new X { … }`) is formatted, a container gets its brace style

## v1.0.0-RC1

Initial release.

* Main CLI executable
* First draft of configuration
* Dixtra as a library
* SBT 2 plugin
* VSCode extension
* Documentation microsite
