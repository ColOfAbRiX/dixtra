# Changelog

## v1.0.0-RC2 (Unreleased)

* `paths`: match the globs from the directory of the configuration file, as `path-overrides` does, so they select the same files under the sbt plugin
* `selector-chain.for-guards`: keep a for guard on one line when it fits
* `dixtra --validate` and `dixtraValidate`: validate the configurations, fail on any problem
* `selector-chain.field-paths`: how a chain of field selections only breaks
* `selector-chain.known-namespaces`: the namespaces whose path starts a chain, instead of the guess
* `compat213`: force the configuration Scala 2.13 needs, and warn when the configuration sets a forced setting to another value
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
