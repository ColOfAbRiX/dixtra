# TODO

[<PRIORITY>][<TYPE>] <description>

## Next

* [HIGH][TASK] Compat213 can avoid enforcing braces for single-expression bodies (but keep
  consistency of branches)
* [HIGH][FEAT] Support special comments tags (NOTE/FIXME/TODO) and align text in them
* [MED][FEAT] Add option to align end-of-line comments
* [MED][FEAT] Add an option to align while ignoring max line width
* [MED][FEAT] Add option to align inside a call site ()

* [HIGH][BUG] UNCONFIRMED: Investigate why .toOption.flatten do not align with the closing curly
  brace here. Seen in src\main\scala\com\colofabrix\scala\beesight\wind\OpenMeteoWind.scala
  
```
Try {
  // Some generic code here
  println("Hello, world!")
}
  .toOption
  .flatten
```
