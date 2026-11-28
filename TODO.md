# TODO

[<PRIORITY>][<TYPE>] <description>

## Next

* [HIGH][FEAT] Introduce known namespaces to not break in selector chains
* [MED][TASK] Test the project OS properties (atomic move, work on links, permissions, UTF, ...)
  across multiple OSes
* [MED][FEAT] Add a command to recursively validate all dixtra configurations in the project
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

* [HIGH][BUG] The arrows in the `case` are not aligned:
```
// See beesight-detection\src\main\scala\com\colofabrix\scala\beesight\detection\jumpevents\SpeedClipper.scala

private[jumpevents] class SpeedClipper private (config: JumpEventsConfig) {

  def clip[F[_]]: fs2.Pipe[F, IndexedPoint, IndexedPoint] =
    _.statefulMapEmits(initialState, drainWindow) { (currentRow, window) =>
      val clipped =
        window match {
          case filled: NonEmptyFilled[IndexedPoint] => clipWindow(filled)
          case other => other
        }

      clipped
        .push(currentRow)
        .swap
    }
```
