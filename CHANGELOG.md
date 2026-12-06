# Changelog

## v1.0.0-RC2 (Unreleased)

* `selector-chain.for-guards`: keep a for guard on one line when it fits
* `dixtra --validate` and `dixtraValidate`: validate the configurations, fail on any problem
* `selector-chain.field-paths`: how a chain of field selections only breaks
* `selector-chain.known-namespaces`: the namespaces whose path starts a chain, instead of the guess
* `compat213`: force the configuration Scala 2.13 needs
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
