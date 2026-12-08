scalaVersion := "3.9.0"

val checkNotFormatted = taskKey[Unit]("Fail unless dixtraCheck fails for files it would format")
val checkFailsBroken = taskKey[Unit]("Fail unless dixtraCheck fails for a file it cannot check")

// The messages of a task result that failed
def failureOf(result: Result[Unit]): List[String] =
  result match {
    case Result.Inc(cause) => Incomplete.allExceptions(cause).toList.map(_.getMessage).distinct
    case Result.Value(_)   => Nil
  }

checkNotFormatted := Def.uncached {
  val expected = List("dixtra: some files are not formatted; the dixtraFormat* tasks format them")
  val actual   = failureOf((Compile / dixtraCheck).result.value)
  if actual != expected then sys.error(s"expected $expected, got $actual")
}

checkFailsBroken := Def.uncached {
  val expected = List("dixtra: some files could not be checked, or a configuration is invalid")
  val actual = failureOf((Compile / dixtraCheck).result.value)
  if actual != expected then sys.error(s"expected $expected, got $actual")
}
