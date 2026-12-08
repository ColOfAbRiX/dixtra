# Changelog

## v1.0.0-RC2 (Unreleased)

### Changed

* **Breaking:** Replace the `--check` flag with the `format`, `check` and `validate` subcommands
* **Breaking:** Rename `--config-string` to `--config-override` and apply it over the configuration of each file
* **Breaking:** Reject `--config-path` together with `--config-override`
* **Breaking:** Exit with 2 on a failure, keeping 1 for unformatted files and for an invalid command line
* **Breaking:** Match the `paths` globs from the directory of the configuration file
* **Breaking:** Rename `selector-chain.object-member` to `capitalised-receiver`, now `always-join` by default
* **Breaking:** Rename `selector-chain.namespace-path` to `package-prefix`
* **Breaking:** Make `keep` the default of `selector-chain.inline-chains`
* **Breaking:** Rename `alignment.assignment-groups` to `definition-groups`
* **Breaking:** Rename `blank-lines.between-alignment-groups` to `between-definition-groups`
* Format each file with its nearest `.dixtra.conf`, also one in a subdirectory of a directory given
* Skip the files given explicitly that `paths` excludes, also in `dixtraFormatOnly`
* Let the most specific of two disagreeing `path-overrides` globs win, instead of failing the file
* Ignore the `path-overrides` of `--config-override`, with a warning
* Tell the files that cannot be checked apart from the unformatted ones in `dixtraCheck*`

### Added

* Add `dixtra validate` and `dixtraValidate` to check the configurations of the paths
* Add `compat213` for output valid in Scala 2.13, warning about the settings it overrides
* Add `body.for-guards` to keep a `for` guard on one line when it fits
* Add `selector-chain.field-paths` for the chains made only of field selections
* Add `selector-chain.known-packages` to name the packages that start a chain

### Fixed

* Write the `end` marker of `force-end` after a multi-line `if`, `match`, `for`, `while`, `try` or `new`
* Keep the parentheses of a multi-line `for` loop while its enumerators fit on one line
* Format the anonymous classes and the containers whose body starts with a comment

## v1.0.0-RC1

Initial release.

* Main CLI executable
* First draft of configuration
* Dixtra as a library
* SBT 2 plugin
* VSCode extension
* Documentation microsite
