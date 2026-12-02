# Changelog

## v1.0.0-RC2 (Unreleased)

* `dixtra --validate` and `dixtraValidate`: validate the configurations, fail on any problem
* `selector-chain.field-paths`: how a chain of field selections only breaks; by default it no longer breaks at `break-at-count`
* `selector-chain.known-namespaces`: the namespaces whose path starts a chain, instead of the guess
* `compat213`: force the braces Scala 2.13 needs, except `package`

## v1.0.0-RC1

Initial release.

* Main CLI executable
* First draft of configuration
* Dixtra as a library
* SBT 2 plugin
* VSCode extension
* Documentation microsite
