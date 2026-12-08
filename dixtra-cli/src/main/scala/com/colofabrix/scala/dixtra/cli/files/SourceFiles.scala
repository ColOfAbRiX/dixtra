package com.colofabrix.scala.dixtra.cli.files

import cats.effect.IO
import cats.syntax.all.*
import com.colofabrix.scala.dixtra.model.PathsConfig
import java.nio.file.*
import java.nio.file.attribute.BasicFileAttributes
import scala.annotation.tailrec
import scala.collection.mutable.ListBuffer
import scala.jdk.CollectionConverters.*
import scala.util.matching.Regex

/**
 * Discovers the Scala sources named by the CLI paths: a file is taken as is and a directory is walked recursively for
 * every `.scala` and `.sbt` file, listed in path order so that the result does not depend on the file system. Hidden
 * directories and `target` directories inside it are skipped, and the files are selected by include and exclude glob
 * patterns relative to an anchor: the directory of the configuration, or else the walked directory.
 */
object SourceFiles {

  /**
   * The source files of every input path, in input order, keeping only the files selected by `filter`. A path that
   * cannot be expanded (for example an unreadable directory) yields a failure instead.
   *
   * @param anchor The directory the globs of `filter` are relative to, or None for each walked directory. A file
   *               outside the anchor is matched by its path relative to the walked directory, and a file given
   *               explicitly outside it is always kept.
   */
  def discover(paths: List[Path], filter: PathsConfig, anchor: Option[Path]): IO[List[Either[FileResult, Path]]] =
    val absoluteAnchor = anchor.map(_.toAbsolutePath.normalize)
    val selection      = Selection(filter.included.map(globRegex), filter.excluded.map(globRegex), absoluteAnchor)
    paths.flatTraverse(expand(_, selection))

  /**
   * The directory `path` is (absolute), or else the one it is in.
   */
  private[cli] def directoryOf(path: Path): Option[Path] =
    val absolute = path.toAbsolutePath.normalize
    if Files.isDirectory(absolute) then Some(absolute) else Option(absolute.getParent)

  // The compiled include and exclude patterns, and the absolute directory they are relative to.
  private final case class Selection(include: List[Regex], exclude: List[Regex], anchor: Option[Path])

  private def expand(path: Path, selection: Selection): IO[List[Either[FileResult, Path]]] =
    IO
      .blocking(Files.isDirectory(path))
      .flatMap { isDirectory =>
        if isDirectory then walkScalaSources(path, selection).map(_.map(_.asRight[FileResult]))
        else IO.pure(List(path).filter(isSelected(None, _, selection)).map(_.asRight[FileResult]))
      }
      .handleError(e => List(FileResult.failed(path, e).asLeft[Path]))

  // The skipped directories are not entered: a `target` directory can hold thousands of files.
  private def walkScalaSources(directory: Path, selection: Selection): IO[List[Path]] =
    IO.blocking {
      val found = ListBuffer.empty[Path]
      val visitor =
        new SimpleFileVisitor[Path] {
          override def preVisitDirectory(dir: Path, attrs: BasicFileAttributes): FileVisitResult =
            if dir != directory && isSkippedDirectory(dir) then FileVisitResult.SKIP_SUBTREE
            else FileVisitResult.CONTINUE

          override def visitFile(file: Path, attrs: BasicFileAttributes): FileVisitResult =
            val isSource = attrs.isRegularFile && isScalaSource(file)
            if isSource && isSelected(Some(directory), file, selection) then
              found += file
            FileVisitResult.CONTINUE
        }
      val _ = Files.walkFileTree(directory, visitor)
      found.toList.sorted
    }

  // A file whose path relative to the anchor (or the walked directory) matches an include pattern, while neither it nor
  // a directory above it matches an exclude one. A file given explicitly (no `directory`) outside the anchor is kept.
  private def isSelected(directory: Option[Path], file: Path, selection: Selection): Boolean =
    val absoluteFile = file.toAbsolutePath.normalize
    val insideAnchor = selection.anchor.filter(absoluteFile.startsWith)
    val relativePath = insideAnchor.map(_.relativize(absoluteFile)).orElse(directory.map(_.relativize(file)))

    relativePath.forall { path =>
      val segments =
        path
          .iterator()
          .asScala
          .map(_.toString)
          .toList

      val prefixes       = segments.indices.map(i => segments.take(i + 1).mkString("/"))
      val relative       = segments.mkString("/")
      val matchesInclude = selection.include.exists(_.matches(relative))
      val excluded       = selection.exclude.exists(pattern => prefixes.exists(pattern.matches))

      matchesInclude && !excluded
    }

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
