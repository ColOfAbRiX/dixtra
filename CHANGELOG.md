# Changelog

## v1.0.0-RC2 (Unreleased)

* `selector-chain.for-guards`: keep a for guard on one line when it fits
* `dixtra --validate` and `dixtraValidate`: validate the configurations, fail on any problem
* `selector-chain.field-paths`: how a chain of field selections only breaks
* `selector-chain.known-namespaces`: the namespaces whose path starts a chain, instead of the guess
* `compat213`: force the configuration Scala 2.13 needs
* Fix: format an anonymous class (`new X { … }`) whose body starts with a comment, and restyle the braces of such a container body

## v1.0.0-RC1

Initial release.

* Main CLI executable
* First draft of configuration
* Dixtra as a library
* SBT 2 plugin
* VSCode extension
* Documentation microsite
