package com.colofabrix.scala.dixtra.cli.files

import cats.effect.IO
import cats.syntax.all.*
import com.colofabrix.scala.dixtra.model.PathsConfig
import java.nio.file.*
import java.nio.file.attribute.BasicFileAttributes
import scala.annotation.tailrec
import scala.collection.mutable.ListBuffer
import scala.jdk.CollectionConverters.*
import scala.util.Try
import scala.util.matching.Regex

/**
 * Discovers the Scala sources named by the CLI paths: a file is taken as is and a directory is walked recursively for
 * every `.scala` and `.sbt` file, listed in path order so that the result does not depend on the file system. Hidden
 * directories and `target` directories inside it are skipped. The files are then selected by include and exclude glob
 * patterns relative to an anchor: the directory of their configuration, or else the walked directory.
 */
object SourceFiles {

  /**
   * A source file found from a CLI path.
   *
   * @param path The file.
   * @param root The directory walked to find it, or None for a file given explicitly.
   */
  final case class SourceFile(path: Path, root: Option[Path])

  /**
   * The include and exclude patterns of a configuration, compiled, and the absolute directory they are relative to, or
   * None for each walked directory.
   */
  final case class Selection private (include: List[Regex], exclude: List[Regex], anchor: Option[Path])

  object Selection {

    /**
     * The selection of `filter`, its patterns relative to `anchor`.
     */
    def apply(filter: PathsConfig, anchor: Option[Path]): Selection =
      new Selection(filter.included.map(globRegex), filter.excluded.map(globRegex), anchor.map(_.toAbsolutePath.normalize))

  }

  /**
   * The source files of every input path, in input order. A path that cannot be expanded (for example an unreadable
   * directory) yields a failure instead.
   */
  def discover(paths: List[Path]): IO[List[Either[FileResult, SourceFile]]] =
    paths.flatTraverse(expand)

  /**
   * True when `selection` keeps `file`: when its path relative to the anchor of `selection` matches an include pattern
   * while neither it nor a directory above it matches an exclude one. A file outside the anchor is matched by its path
   * relative to the walked directory, and one given explicitly is then always kept.
   */
  def isSelected(file: SourceFile, selection: Selection): Boolean =
    val absoluteFile =
      file
        .path
        .toAbsolutePath
        .normalize
    val insideAnchor = selection.anchor.filter(absoluteFile.startsWith)

    val relative =
      insideAnchor
        .flatMap(anchor => Try(anchor.relativize(absoluteFile)).toOption)
        .orElse(file.root.flatMap(root => Try(root.relativize(file.path)).toOption))

    relative.forall { path =>
      val segments =
        path
          .iterator()
          .asScala
          .map(_.toString)
          .toList
      matches(segments, selection)
    }

  /**
   * The directory `path` is (absolute), or else the one it is in.
   */
  private[cli] def directoryOf(path: Path): Option[Path] =
    val absolute = path.toAbsolutePath.normalize
    if Files.isDirectory(absolute) then Some(absolute) else Option(absolute.getParent)

  private def expand(path: Path): IO[List[Either[FileResult, SourceFile]]] =
    IO
      .blocking(Files.isDirectory(path))
      .flatMap { isDirectory =>
        if isDirectory then walkScalaSources(path).map(_.map(file => SourceFile(file, Some(path)).asRight[FileResult]))
        else IO.pure(List(SourceFile(path, None).asRight[FileResult]))
      }
      .handleError(e => List(FileResult.failed(path, e).asLeft[SourceFile]))

  // The skipped directories are not entered: a `target` directory can hold thousands of files.
  private def walkScalaSources(directory: Path): IO[List[Path]] =
    IO.blocking {
      val found = ListBuffer.empty[Path]
      val visitor =
        new SimpleFileVisitor[Path] {
          override def preVisitDirectory(dir: Path, attrs: BasicFileAttributes): FileVisitResult =
            if dir != directory && isSkippedDirectory(dir) then FileVisitResult.SKIP_SUBTREE
            else FileVisitResult.CONTINUE

          override def visitFile(file: Path, attrs: BasicFileAttributes): FileVisitResult =
            if attrs.isRegularFile && isScalaSource(file) then
              found += file
            FileVisitResult.CONTINUE
        }
      val _ = Files.walkFileTree(directory, visitor)
      found.toList.sorted
    }

  // A file whose path segments match an include pattern, while neither it nor a directory above it matches an exclude
  // one.
  private def matches(segments: List[String], selection: Selection): Boolean =
    val prefixes       = segments.indices.map(i => segments.take(i + 1).mkString("/"))
    val relative       = segments.mkString("/")
    val matchesInclude = selection.include.exists(_.matches(relative))
    val excluded       = selection.exclude.exists(pattern => prefixes.exists(pattern.matches))

    matchesInclude && !excluded

  // A glob as a regular expression: `**/` matches any number of directories, `**` anything, `*` anything within a
  // segment, `?` one character within one.
  private[cli] def globRegex(glob: String): Regex =
    @tailrec
    def loop(rest: List[Char], acc: StringBuilder): String =
      rest match {
        case '*' :: '*' :: '/' :: tail => loop(tail, acc.append("(?:.*/)?"))
        case '*' :: '*' :: tail        => loop(tail, acc.append(".*"))
        case '*' :: tail               => loop(tail, acc.append("[^/]*"))
        case '?' :: tail               => loop(tail, acc.append("[^/]"))
        case c :: tail                 => loop(tail, acc.append(Regex.quote(c.toString)))
        case Nil                       => acc.toString
      }
    loop(glob.replace('\\', '/').toList, new StringBuilder).r

  private[dixtra] def isScalaSource(path: Path): Boolean =
    val name = path.getFileName.toString
    name.endsWith(".scala") || name.endsWith(".sbt")

  // A hidden directory (`.git`, `.history`, `.metals`, ...) or a `target` build directory below the walked directory:
  // these hold tool state and build output, not sources.
  private def isSkippedDirectory(dir: Path): Boolean =
    val name = Option(dir.getFileName).fold("")(_.toString)
    name.startsWith(".") || name == "target"

}
