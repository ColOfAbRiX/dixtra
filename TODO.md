# TODO

[<PRIORITY>][<TYPE>] <description>

## Next

* [MED][FEAT] Support special comments tags (NOTE/FIXME/TODO) and align text in them
* [MED][FEAT] Add option to align end-of-line comments
* [MED][FEAT] Add an option to align while ignoring max line width
* [MED][FEAT] Extend `// dixtra:` comment to support custom inline config overried
* [MED][FEAT] Add option to align inside a call site ()
* [MED][TASK] Compat213 can avoid enforcing braces for single-expression bodies (but keep
  consistency of branches)

* [LOW][TASK] Test the project OS properties (atomic move, work on links, permissions, UTF, ...)
  across multiple OSes
* [LOW][BUG] This case I don't like but it might be a case of bad initial code:
```
val notes =
  Option
    .when(leading.nonEmpty) {
      s"  ${leading.size} computed metrics precede the golden export (the Viewer skips the leading sample of recordings without a units row)"
    }
    .toList ++
    Option
      .when(quirkZone.nonEmpty) {
        s"  ${quirkZone.size} golden head rows are computed by the Viewer over shortened windows and are not compared"
      }
      .toList
```
