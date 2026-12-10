# Introduction

Dixtra is an opinionated formatter for Scala 3. Its primary goal is visual consistency and clarity across constructs.

Other Scala formatters let you tune typographic details: where the parentheses go, how the indentation works, when a
comma is written.

Dixtra treats the code as having _visual features_ that must be formatted as a unit, and gives you fewer settings, so
that the result is consistent by construction.

## Design Principles

These are the principles used to develop and design Dixtra:

### Format visual features

Dixtra formats visual features:

- alignment blocks
- blank lines
- bodies
- braces
- call site
- definition site
- selector chain

and as such they are formatted as a unit. For example, a definition site with multiple parameter groups
will uniformly format the parameters.

### Consistency across the code

The same visual feature must format the same, everywhere in the code. For example, a selector chain that is a
whole body breaks at 3 selections wherever it is. The settings can make exceptions on purpose: by default a chain in
the enumerators of a `for` or in the arguments of a call breaks only when it does not fit, and so does a path of field
selections like `config.server.port`.

### One concept per line

Strongly favour having one "concept" per line. This can be a selector chain, the name of a function, a
member, a parameter and more. Scala allows so much flexibility that the code can become easily unreadable.

### Opinionated

Ultimately, Dixtra is a personal project, aimed at long-standing frustrations with the existing formatters, and it
deliberately favours a single view of styling over more configuration.

## Ways to use it

- [The sbt plugin](sbt-plugin.md), for a project that builds with sbt 2.
- [The command line](command-line.md), `dixtra`, for any project, and for the files that are not part of a build.
- [The VS Code extension](vscode.md), to format the file that is open in the editor.
- [The library](library.md), `dixtra-core`, to format code from a program.

All of them run the same formatter. The sbt plugin, the command line and the VS Code extension read the same
configuration files.

## Where to go next

- [Setup](usage.md): install Dixtra, then format and check a project.
- [Configuration](configuration.md): the `.dixtra.conf` file, and the [settings
  reference](configuration.md#the-settings-reference) with an example for every value.
- [Rules and limitations](rules.md): the rules that have no setting, and what Dixtra cannot parse yet.
- [Building from source](building.md): build the formatter, the command line, the sbt plugin and the VS Code extension.
