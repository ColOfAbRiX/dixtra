scalaVersion := "3.9.0"

val checkNamesFormat = taskKey[Unit]("Fail unless dixtraCheck fails naming the task that formats the files")
val checkFailsBroken = taskKey[Unit]("Fail unless dixtraCheck fails for a file it cannot check")

// The messages of a task result that failed
def failureOf(result: Result[Unit]): List[String] =
  result match {
    case Result.Inc(cause) => Incomplete.allExceptions(cause).toList.map(_.getMessage).distinct
    case Result.Value(_)   => Nil
  }

checkNamesFormat := Def.uncached {
  val project  = thisProjectRef.value.project
  val expected = List(s"dixtra: some files are not formatted; run `$project / Compile / dixtraFormat` to format them")
  val actual   = failureOf((Compile / dixtraCheck).result.value)
  if actual != expected then sys.error(s"expected $expected, got $actual")
}

checkFailsBroken := Def.uncached {
  val expected =
    List("dixtra: some files could not be checked, or a configuration is invalid; the problems are listed above")
  val actual = failureOf((Compile / dixtraCheck).result.value)
  if actual != expected then sys.error(s"expected $expected, got $actual")
}
