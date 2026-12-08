
# Configuration

Dixtra gets its configuration from `.dixtra.conf` files, written in
[HOCON](https://github.com/lightbend/config/blob/master/HOCON.md), the format of the reference configuration of the
command line.

```conf
config-version = 1.0.0

max-column = 100

braces { style = stroustrup, if = force-braces }
paths.excluded = ["**/generated/**"]
```

A project overrides only the settings it changes. Every setting that is not written keeps its default, listed with an
example for every value in the [settings reference](#the-settings-reference).

## Which file applies

For each file it formats, Dixtra uses the nearest `.dixtra.conf` in the directory of the file, or in a directory above
it. Without one, it uses the defaults.

The lookup stops at the first configuration found: a `.dixtra.conf` in a subdirectory does not inherit the one of the
directory above it. Put the settings that apply to a whole project in the configuration of its root, and the ones that
apply to a subtree in the configuration of that subtree.

## Replacing or overriding the configuration

A file given with `--config-path` replaces the lookup: no `.dixtra.conf` is read at all, and the file applies to every
file formatted. The sbt plugin has the same option, as `dixtraConfig`, but no equivalent of `--config-override`.

Settings given with `--config-override` apply over the configuration of each file, the `.dixtra.conf` found for it: a
setting of the override beats the same setting of the `.dixtra.conf`, its `path-overrides` included. The override cannot
have `path-overrides` of its own: they are ignored with a warning. The two options cannot be given together.

```shell
dixtra format --config-path build/.dixtra.conf src
dixtra format --config-override "max-column = 80, braces.style = allman" src
```

## The top-level settings

| Setting           | Default | What it does                                                                                                                                                                                                                         |
| Setting          | Default | What it does                                                                                                                                                                                                           |
| `config-version` | `1.0.0` | The version of the schema of the configuration. See [configuration version](#configuration-version)                                                                                                                    |
| `max-column`     | `120`   | The longest a line can be. A construct whose one-line form does not fit within this width breaks                                                                                                                       |
| `compat213`      | `false` | Whether the output must also be valid Scala 2.13, for the sources of a project cross-compiled for Scala 2.13 and Scala 3                                                                                              |

### Configuration version

`config-version` is the version of the schema of the configuration, the settings and the values they take, not the
version of Dixtra. It is a [semantic version](https://semver.org/), `MAJOR.MINOR.PATCH`, and Dixtra reads a
configuration according to how its version compares with the version of the schema that Dixtra reads:

- **No version.** A configuration without `config-version` is read as the current version.
- **Another major version.** The configuration is rejected, instead of being half understood.
- **A newer minor version.** The configuration is read, with a warning to update Dixtra to read its newest settings.
- **A newer patch version, or an older minor or patch version.** The configuration is read silently.

A version that is not of the form `MAJOR.MINOR.PATCH` is rejected.

### Column width

This settings ensure that no line will exceed this width.

### Scala 2.13 compatibility

`compat213` keeps the output valid Scala 2.13 too, for the sources of a project cross-compiled for Scala 2.13 and
Scala 3. When it is `true`, Dixtra forces the configuration required by Scala 2.13, whatever the rest of the
configuration says; every other setting keeps its value:

```scala
def f = {
  a()
  b()
}
```

The settings it forces are:

| Setting                                                                                            | Forced value   |
| -------------------------------------------------------------------------------------------------- | -------------- |
| `braces.package`, `braces.case-body`                                                               | `keep`         |
| Every other construct of `braces`: `braces.class`, `braces.def`, `braces.if`, ...                  | `force-braces` |
| `braces.single-expr.*`: `def`, `val`, `lazy-val`, `var`, `given-alias`, `lambda-body`, `case-body` | `keep`         |
| `body.semicolon-statements`                                                                        | `keep`         |

A configuration that sets one of them to another value gets a warning naming the setting, its value and the forced
value, for example `braces.if = force-indent (line 2) is ignored: compat213 forces braces.if = force-braces`. A setting
left to its default never warns.

A source that is valid only in Scala 3 is still formatted, but the setting does not make it valid Scala 2.13. A source
that is Scala 2 is still rejected. The setting can be set in a [`path-overrides`](reference/path-overrides.md) entry, so
only some files are formatted in compatibility mode; the settings of an entry with `compat213` are checked in the same
way.

## The settings reference

The settings are split into one page per group. Each page lists the settings, their defaults and an example for every
value they take.

| Group                                           | What it holds                                                                                |
| ----------------------------------------------- | -------------------------------------------------------------------------------------------- |
| [braces](reference/braces.md)                   | The braces, the `end` markers or the indentation of every construct, and where the braces go |
| [body](reference/body.md)                       | Whether a body stays on the line of its separator, or goes below it                          |
| [selector-chain](reference/selector-chain.md)   | When a chain of selections breaks, and how                                                   |
| [alignment](reference/alignment.md)             | What lines up in columns                                                                     |
| [blank-lines](reference/blank-lines.md)         | The blank lines at the edges of the bodies, between groups and before the scaladocs          |
| [call-site](reference/call-site.md)             | The arguments of a call and the elements of a tuple: groups and commas                       |
| [definition-site](reference/definition-site.md) | The parameters of a `def` or of a class, and the selectors of an import: groups and commas   |
| [overflow](reference/overflow.md)               | What happens to what goes past `max-column`                                                  |
| [housekeeping](reference/housekeeping.md)       | The trailing whitespace, the line break at the end of the file, the line endings             |
| [paths](reference/paths.md)                     | The files of a directory to format                                                           |
| [path-overrides](reference/path-overrides.md)   | Other settings for some of the files                                                         |

## Settings for some files

`path-overrides` gives some files other settings. Each key is a glob, with the syntax of `paths` (`*`, `**`, `?`), and
its section holds the settings of the files it matches:

```confs
path-overrides {
  "src/main/scala/legacy/**" { definition-site.trailing-commas = never, call-site.trailing-commas = never }
  "build.sbt" { housekeeping.enforce-eof = false }
}
```

- **Globs** are relative to the directory of the configuration file that declares them. A file outside that directory
  never matches. A glob holding a `.` must be quoted, or HOCON reads the `.` as a section separator.
- **Settings.** A section can set any setting but `paths`, `config-version` and `path-overrides`: those are ignored with
  a warning, as unknown settings are.
- **Precedence.** A file gets the settings of every glob its path matches, over the rest of the configuration: a setting
  in an override beats the same setting written outside `path-overrides`.
- **Conflicts.** When two matching globs give a setting different values, the most specific glob wins: the one with more
  literal path segments, those without `*` or `?` (`src/test/**` has two, `**/test/**` one); on a tie, the one written
  later in the file. A warning names the setting and both globs. An invalid value in an override fails the whole
  configuration.

The details of the globs are in [path overrides](reference/path-overrides.md).

## Ignoring the formatting

The code between a `dixtra: off` comment and a `dixtra: on` comment stays exactly as written:

```scala
object Matrices {
  val a = 1

  // dixtra: off
  val identity = Array(
    1, 0,
    0, 1,
  )
  // dixtra: on
}
```

- **Unclosed regions.** Without a `dixtra: on`, the region runs to the end of the file. A `// dixtra: off` at the top of
  a file leaves the whole file as written.
- **Nesting.** An `off` inside a region, or an `on` outside one, does nothing.
- **The markers themselves** are laid out like any other comment. Only the code between them is protected.

## Disabling Dixtra for a subproject

The `dixtra: off` markers protect regions of one file. To leave the sources and build files of a whole sbt subproject as
written, turn the plugin off for that subproject:

```scala
lazy val myProject = 
  project
    .in(file("myProject"))
    .disablePlugins(DixtraPlugin)
```

The plugin then adds nothing to the subproject: its sources are not formatted on compile, and none of the
`dixtraFormat*` or `dixtraCheck*` tasks run for it.
