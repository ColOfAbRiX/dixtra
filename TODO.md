# TODO

[<PRIORITY>][<TYPE>] <description>

## Next

* [HIGH][BUG] `for` loops: the author's parentheses become braces when the loop goes multi-line

  A `for` loop is laid out by what fits, not by what the author wrote: `ForRenderer.bracedLoop` emits
  `for (` when the whole loop can sit on one line and `for {` otherwise, so a multi-line loop turns
  its parentheses into braces even with `braces.for = keep`. Measured on one input,
  `for ((h, f) <- tests) { … }` with a four-statement body:
  - default configuration: output is braceless, `for (h, f) <- tests do` with the body indented
  - `compat213 = true`: output is `for { … } { … }`
  - `braces.for = keep`: output is still `for { … } { … }`, the parentheses are lost
  - `braces.for = keep` with an already braced source: stays `for { … } { … }`
  - `braces.for = keep` with a braceless source (`for (a, b) <- tests do`): stays as written
  - `for … yield` in parentheses: stays as written in every mode

  This is not a Scala 2.13 issue: `compat213` only picks the braced rewrite instead of the braceless
  one, which is why fixing it does not depend on compatibility mode.

  Expected: with `braces.for = keep`, keep the author's delimiter. A split loop written with
  parentheses stays `for ( … ) {` with the body below it (valid Scala 2.13 with a single generator),
  one written with braces stays braced. Multi-generator parenthesised loops that must split keep
  `;`-separated continuations:
  ```scala
  for (a <- xs;
       b <- ys) {
    …
  }
  ```
  Decide as well whether `braces.for = force-braces` should keep rewriting parentheses: the
  minimal-diff rule (a pass never adds braces the author did not write, cf. the `package` decision in
  `compatBracePolicy`) says it should not.

  Code seam: `RenderContext.braceStyle` turns `keep` into `ForceBraces` for any source with a
  delimiter (`(` counts), and `ForRenderer.bracedLoop` never looks at which delimiter the source
  used. Add one test per row of the table above.

* [HIGH][BUG] A `new X { … }` whose body starts with a comment is never formatted

  An anonymous-class template (`in new HeaderScope { … }`, `new Foo { … }`) whose first statement
  carries a leading comment is emitted as verbatim, whitespace-normalised source instead of being
  rendered: from that comment to the end of the template body the author's layout survives (`Seq(`
  stays on the `val` line, alignment padding is collapsed away, over-long lines are not wrapped,
  selector chains are not broken, multi-line `for` loops are not restructured, adjacent `val`s are
  not aligned). A comment anywhere else does not trigger it, a first statement with no comment
  formats normally, and plain blocks (`in { … }`) and `object`/`class` bodies with a comment first
  format normally, so it is specific to `Term.NewAnonymous` with a comment as the opening statement.

  Seen on `../figlet4s/figlet4s-core/…/FIGfontParametersSpecs.scala`: the tests whose body opens
  with `// format: off` came out untouched, every test whose body opens with a `val` came out fully
  formatted, which is what made the `for` loops in that file look inconsistent.

  Reproduction matrix (16 clones in /tmp/opencode/forbisect, `compat213 = true`):
  - `new HeaderScope {` + comment first: verbatim (F9, F12, F13)
  - `new HeaderScope {` + `val` first, comments later: rendered (F10, F11, F15)
  - `in { … }` + comment first: rendered (F7); `object` + comment first: rendered (F6)

  Suspect the own-source fallback (`ctx.ownSourceDoc`) being applied to the whole
  `Term.NewAnonymous` (or its template) when comment attachment takes an unexpected path, the same
  family as the earlier `Term.AnonymousFunction` gap. Re-check on a fresh clone, then add one test
  per row of the matrix above.

* [MED][TASK] Test the project OS properties (atomic move, work on links, permissions, UTF, ...)
  across multiple OSes
* [MED][FEAT] Add a CLI command to recursively validate all dixtra configurations in the project
* [MED][FEAT] Support special comments tags (NOTE/FIXME/TODO) and align text in them
* [MED][FEAT] Add option to align end-of-line comments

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
