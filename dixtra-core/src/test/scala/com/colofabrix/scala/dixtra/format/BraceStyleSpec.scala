package com.colofabrix.scala.dixtra.format

import com.colofabrix.scala.dixtra.*
import com.colofabrix.scala.dixtra.model.*
import com.colofabrix.scala.dixtra.model.BracePolicy.*
import com.colofabrix.scala.dixtra.testkit.LayoutRows
import org.scalatest.matchers.should.Matchers
import org.scalatest.wordspec.AnyWordSpec

/**
 * The brace style of each construct (`braces` in the configuration), one setting at a time: each row sets one construct
 * to one style and formats an input written in another style. A new construct or style costs rows, not specs.
 */
class BraceStyleSpec extends AnyWordSpec with Matchers with LayoutRows {

  private val withBlock = "def f = {\n  val a = 1\n  a + 1\n}\n"
  private val noBlock   = "def f =\n  val a = 1\n  a + 1\n"

  // (construct, style, input, expected)
  private val rows: List[(Construct, BracePolicy, String, String)] =
    List(
      // Containers
      (
        Construct.Class,
        ForceBraces,
        "class A:\n  val x = 1\n",
        "class A {\n  val x = 1\n}\n",
      ),
      (
        Construct.Class,
        ForceIndent,
        "class A {\n  val x = 1\n}\n",
        "class A:\n  val x = 1\n",
      ),
      (
        Construct.Class,
        ForceEnd,
        "class A {\n  val x = 1\n}\n",
        "class A:\n  val x = 1\nend A\n",
      ),
      (
        Construct.Class,
        Keep,
        "class A:\n  val x = 1\n",
        "class A:\n  val x = 1\n",
      ),
      (
        Construct.Class,
        Keep,
        "class A:\n  val x = 1\nend A\n",
        "class A:\n  val x = 1\nend A\n",
      ),
      (
        Construct.Class,
        ForceBraces,
        "class A:\n  val x = 1\nend A\n",
        "class A {\n  val x = 1\n}\n",
      ),
      (
        Construct.AbstractClass,
        ForceIndent,
        "abstract class A {\n  val x = 1\n}\n",
        "abstract class A:\n  val x = 1\n",
      ),
      (
        Construct.CaseClass,
        ForceBraces,
        "case class A(x: Int)\n",
        "case class A(x: Int)\n",
      ),
      (
        Construct.CaseClass,
        ForceBraces,
        "case class A(x: Int):\n  val y = x\n",
        "case class A(x: Int) {\n  val y = x\n}\n",
      ),
      (
        Construct.Object,
        ForceBraces,
        "object A:\n  val x = 1\n",
        "object A {\n  val x = 1\n}\n",
      ),
      (
        Construct.Object,
        ForceBraces,
        "object A\n",
        "object A\n",
      ),
      (
        Construct.Object,
        ForceIndent,
        "object A {\n  val x = 1\n}\n",
        "object A:\n  val x = 1\n",
      ),
      (
        Construct.Trait,
        ForceBraces,
        "trait A:\n  def x: Int\n",
        "trait A {\n  def x: Int\n}\n",
      ),
      (
        Construct.Enum,
        ForceBraces,
        "enum Color:\n  case Red, Green\n",
        "enum Color {\n  case Red, Green\n}\n",
      ),
      (
        Construct.Enum,
        ForceIndent,
        "enum Color {\n  case Red, Green\n}\n",
        "enum Color:\n  case Red, Green\n",
      ),
      (
        Construct.GivenInstance,
        ForceBraces,
        "given Ordering[Int] with\n  def compare(a: Int, b: Int) = a - b\n",
        "given Ordering[Int] with {\n  def compare(a: Int, b: Int) = a - b\n}\n",
      ),
      (
        Construct.GivenInstance,
        ForceIndent,
        "given Ordering[Int] with {\n  def compare(a: Int, b: Int) = a - b\n}\n",
        "given Ordering[Int] with\n  def compare(a: Int, b: Int) = a - b\n",
      ),
      (
        Construct.Extension,
        ForceBraces,
        "extension (x: Int)\n  def a = x\n  def b = x\n",
        "extension (x: Int) {\n  def a = x\n  def b = x\n}\n",
      ),
      (
        Construct.Extension,
        ForceIndent,
        "extension (x: Int) {\n  def a = x\n  def b = x\n}\n",
        "extension (x: Int)\n  def a = x\n  def b = x\n",
      ),
      (
        Construct.Package,
        ForceIndent,
        "package a {\n  object B\n}\n",
        "package a\n\nobject B\n",
      ),
      (
        Construct.Package,
        ForceBraces,
        "package a\n\nobject B\n",
        "package a {\n\n  object B\n\n}\n",
      ),
      (
        Construct.Package,
        ForceBraces,
        "package a\n\n/**\n * Doc\n */\nobject B\n",
        "package a {\n\n  /**\n   * Doc\n   */\n  object B\n\n}\n",
      ),
      (
        Construct.Package,
        ForceIndent,
        "package a {\n\n  /**\n   * Doc\n   */\n  object B\n}\n",
        "package a\n\n/**\n * Doc\n */\nobject B\n",
      ),
      (
        Construct.Package,
        ForceBraces,
        "package a\n\nobject B {\n  val s =\n    \"\"\"x\ny\"\"\"\n}\n",
        "package a {\n\n  object B {\n    val s =\n      \"\"\"x\ny\"\"\"\n  }\n\n}\n",
      ),
      // Terms
      (
        Construct.NewAnonymous,
        ForceIndent,
        "val r =\n  new Runnable {\n    def run() = println(1)\n  }\n",
        "val r =\n  new Runnable:\n    def run() = println(1)\n",
      ),
      (
        Construct.NewAnonymous,
        ForceBraces,
        "val r =\n  new Runnable:\n    def run() = println(1)\n",
        "val r =\n  new Runnable {\n    def run() = println(1)\n  }\n",
      ),
      (
        Construct.Try,
        ForceIndent,
        "def f =\n  try {\n    a()\n  } catch {\n    case e: Exception => b()\n  } finally {\n    c()\n  }\n",
        "def f =\n  try\n    a()\n  catch\n    case e: Exception => b()\n  finally\n    c()\n",
      ),
      (
        Construct.Try,
        ForceBraces,
        "def f =\n  try\n    a()\n  catch\n    case e: Exception => b()\n  finally\n    c()\n",
        "def f =\n  try {\n    a()\n  } catch {\n    case e: Exception => b()\n  } finally {\n    c()\n  }\n",
      ),
      (
        Construct.Match,
        ForceBraces,
        "def f(x: Int) =\n  x match\n    case 1 => a\n    case _ => b\n",
        "def f(x: Int) =\n  x match {\n    case 1 => a\n    case _ => b\n  }\n",
      ),
      (
        Construct.Match,
        ForceIndent,
        "def f(x: Int) =\n  x match {\n    case 1 => a\n    case _ => b\n  }\n",
        "def f(x: Int) =\n  x match\n    case 1 => a\n    case _ => b\n",
      ),
      (
        Construct.While,
        ForceBraces,
        "def f =\n  while i < 10 do\n    i += 1\n",
        "def f =\n  while (i < 10) {\n    i += 1\n  }\n",
      ),
      (
        Construct.While,
        ForceIndent,
        "def f =\n  while (i < 10) {\n    i += 1\n  }\n",
        "def f =\n  while i < 10 do\n    i += 1\n",
      ),
      (
        Construct.While,
        Keep,
        "def f =\n  while (i < 10) i += 1\n",
        "def f =\n  while (i < 10) i += 1\n",
      ),
      (
        Construct.If,
        ForceBraces,
        "def f =\n  if a then\n    b\n  else\n    c\n",
        "def f =\n  if (a) {\n    b\n  } else {\n    c\n  }\n",
      ),
      (
        Construct.If,
        ForceIndent,
        "def f =\n  if (a) {\n    b\n  } else {\n    c\n  }\n",
        "def f =\n  if a then\n    b\n  else\n    c\n",
      ),
      (
        Construct.If,
        ForceBraces,
        "def f = if (a) b else c\n",
        "def f = if (a) b else c\n",
      ),
      (
        Construct.For,
        ForceIndent,
        "def f =\n  for {\n    a <- xs\n    b <- ys\n  } {\n    println(a)\n  }\n",
        "def f =\n  for\n    a <- xs\n    b <- ys\n  do\n    println(a)\n",
      ),
      (
        Construct.For,
        ForceBraces,
        "def f =\n  for\n    a <- xs\n    b <- ys\n  do\n    println(a)\n",
        "def f =\n  for {\n    a <- xs\n    b <- ys\n  } {\n    println(a)\n  }\n",
      ),
      (
        Construct.For,
        ForceIndent,
        "def f =\n  for (x <- xs) {\n    println(x)\n  }\n",
        "def f =\n  for x <- xs do\n    println(x)\n",
      ),
      (
        Construct.ForYield,
        ForceIndent,
        "def f =\n  for {\n    a <- xs\n    b <- ys\n  } yield a + b\n",
        "def f =\n  for\n    a <- xs\n    b <- ys\n  yield\n    a + b\n",
      ),
      (
        Construct.ForYield,
        ForceBraces,
        "def f =\n  for\n    a <- xs\n    b <- ys\n  yield\n    a + b\n",
        "def f =\n  for {\n    a <- xs\n    b <- ys\n  } yield {\n    a + b\n  }\n",
      ),
      (
        Construct.ForYield,
        ForceBraces,
        "def f =\n  for\n    a <- xs\n    b <- ys\n  yield a\n",
        "def f =\n  for {\n    a <- xs\n    b <- ys\n  } yield a\n",
      ),
      // Bodies
      (
        Construct.Def,
        ForceBraces,
        noBlock,
        withBlock,
      ),
      (
        Construct.Def,
        ForceIndent,
        withBlock,
        noBlock,
      ),
      (
        Construct.Def,
        Keep,
        withBlock,
        withBlock,
      ),
      (
        Construct.Def,
        ForceEnd,
        withBlock,
        noBlock + "end f\n",
      ),
      (
        Construct.Def,
        ForceBraces,
        "def f = 1\n",
        "def f = 1\n",
      ),
      (
        Construct.Val,
        ForceBraces,
        "val f =\n  val a = 1\n  a + 1\n",
        "val f = {\n  val a = 1\n  a + 1\n}\n",
      ),
      (
        Construct.Val,
        ForceEnd,
        "val f = {\n  val a = 1\n  a + 1\n}\n",
        "val f =\n  val a = 1\n  a + 1\nend f\n",
      ),
      (
        Construct.LazyVal,
        ForceBraces,
        "lazy val f =\n  val a = 1\n  a + 1\n",
        "lazy val f = {\n  val a = 1\n  a + 1\n}\n",
      ),
      (
        Construct.Var,
        ForceBraces,
        "var f =\n  val a = 1\n  a + 1\n",
        "var f = {\n  val a = 1\n  a + 1\n}\n",
      ),
      (
        Construct.GivenAlias,
        ForceBraces,
        "given f: Int =\n  val a = 1\n  a + 1\n",
        "given f: Int = {\n  val a = 1\n  a + 1\n}\n",
      ),
      (
        Construct.PackageObject,
        ForceIndent,
        "package object a {\n  def x = 1\n}\n",
        "package object a:\n  def x = 1\n",
      ),
      (
        Construct.PackageObject,
        ForceBraces,
        "package object a:\n  def x = 1\n",
        "package object a {\n  def x = 1\n}\n",
      ),
      (
        Construct.CaseBody,
        ForceBraces,
        "def f(x: Int) =\n  x match {\n    case 1 =>\n      a()\n      b()\n    }\n",
        "def f(x: Int) =\n  x match {\n    case 1 => {\n      a()\n      b()\n    }\n  }\n",
      ),
      (
        Construct.CaseBody,
        ForceIndent,
        "def f(x: Int) =\n  x match {\n    case 1 => {\n      a()\n      b()\n    }\n  }\n",
        "def f(x: Int) =\n  x match {\n    case 1 =>\n      a()\n      b()\n  }\n",
      ),
      (
        Construct.LambdaBody,
        ForceIndent,
        "val g =\n  (x: Int) => {\n    val y = x\n    y\n  }\n",
        "val g =\n  (x: Int) =>\n    val y = x\n    y\n",
      ),
      (
        Construct.LambdaBody,
        Keep,
        "val g =\n  (x: Int) => {\n    val y = x\n    y\n  }\n",
        "val g =\n  (x: Int) => {\n    val y = x\n    y\n  }\n",
      ),
      (
        Construct.LambdaArgument,
        ForceIndent,
        "def f =\n  xs.map { x =>\n    val y = x\n    y\n  }\n",
        "def f =\n  xs.map: x =>\n    val y = x\n    y\n",
      ),
      (
        Construct.LambdaArgument,
        ForceBraces,
        "def f =\n  xs.map: x =>\n    val y = x\n    y\n",
        "def f =\n  xs.map { x =>\n    val y = x\n    y\n  }\n",
      ),
      (
        Construct.LambdaArgument,
        ForceIndent,
        "def f = xs.map { x => x + 1 }\n",
        "def f = xs.map { x => x + 1 }\n",
      ),
      (
        Construct.LambdaArgument,
        ForceIndent,
        "def f =\n  xs.map { x =>\n    val y = x\n    y\n  }.filter(_ > 0).sum\n",
        "def f =\n  xs\n    .map { x =>\n      val y = x\n      y\n    }\n    .filter(_ > 0)\n    .sum\n",
      ),
      (
        Construct.Def,
        ForceEnd,
        "object A {\n  def f =\n    a\n    b\n    // done\n  end f\n}\n",
        "object A {\n  def f =\n    a\n    b\n    // done\n  end f\n}\n",
      ),
      (
        Construct.Def,
        ForceBraces,
        "object A {\n  def f =\n    a\n    b\n    // done\n  end f\n}\n",
        "object A {\n  def f = {\n    a\n    b\n    // done\n  }\n}\n",
      ),
      (
        Construct.Def,
        ForceIndent,
        "object A {\n  def f =\n    a\n    b\n    // done\n  end f\n}\n",
        "object A {\n  def f =\n    a\n    b\n    // done\n}\n",
      ),
    )

  "each brace style" should {
    layoutRows(
      rows.map {
        case (construct, policy, input, expected) =>
          (s"${construct.key} as ${policy.key}", withBraces(construct -> policy), input, expected)
      },
    )
  }

  "a package clause that gets braces" should {

    "have its members laid out again at the column they move to" in {
      val input    = "package a\n\nobject B {\n  val x = compute(firstArgument, second)\n}\n"
      val expected = "package a {\n\n  object B {\n    val x =\n      compute(firstArgument, second)\n  }\n\n}\n"
      val config   = withBraces(Construct.Package -> ForceBraces).copy(maxColumn = 40)

      input should formatStablyTo(expected, config)
    }

  }

  "the end markers of statements in a block" should {

    "be written for a braceless construct set to force-end" in {
      val input    = "def f(x: Int) =\n  println(x)\n  x match {\n    case 1 => a\n    case _ => b\n  }\n"
      val expected = "def f(x: Int) =\n  println(x)\n  x match\n    case 1 => a\n    case _ => b\n  end match\n"

      input should formatTo(expected, withBraces(Construct.Match -> ForceEnd))
    }

    "be removed for a construct set to force-indent" in {
      val input    = "def f(x: Int) =\n  println(x)\n  x match\n    case 1 => a\n    case _ => b\n  end match\n"
      val expected = "def f(x: Int) =\n  println(x)\n  x match\n    case 1 => a\n    case _ => b\n"
      input should formatTo(expected, withBraces(Construct.Match -> ForceIndent))
    }

    "not count as a member of a single-member extension group" in {
      val input    = "extension (x: Int) {\n  def a =\n    val y = x\n    y\n  end a\n}\n"
      val expected = input
      input should formatTo(expected, withBraces(Construct.Extension -> ForceIndent, Construct.Def -> ForceEnd))
    }

    "be removed when the construct gets braces" in {
      val input    = "def f(x: Int) =\n  println(x)\n  x match\n    case 1 => a\n    case _ => b\n  end match\n"
      val expected = "def f(x: Int) =\n  println(x)\n  x match {\n    case 1 => a\n    case _ => b\n  }\n"
      input should formatTo(expected, withBraces(Construct.Match -> ForceBraces))
    }

  }

  "the end markers of bodies" should {

    "be written after an if that is the body of a def" in {
      val input    = "def f =\n  if c then\n    a()\n    b()\n  else\n    d()\n"
      val expected = "def f =\n  if c then\n    a()\n    b()\n  else\n    d()\n  end if\n"
      input should formatStablyTo(expected, withBraces(Construct.If -> ForceEnd))
    }

    "be written after a match that is the body of a val" in {
      val input    = "val v =\n  x match\n    case 1 => a\n    case _ => b\n"
      val expected = "val v =\n  x match\n    case 1 => a\n    case _ => b\n  end match\n"
      input should formatStablyTo(expected, withBraces(Construct.Match -> ForceEnd))
    }

    "be written before the end marker of the def they are the body of" in {
      val input    = "def f =\n  while c do\n    a()\n    b()\nend f\n"
      val expected = "def f =\n  while c do\n    a()\n    b()\n  end while\nend f\n"
      input should formatStablyTo(expected, withBraces(Construct.While -> ForceEnd, Construct.Def -> ForceEnd))
    }

    "be written after a try that is the body of a def" in {
      val input    = "def f =\n  try\n    a()\n    b()\n  finally\n    c()\n"
      val expected = "def f =\n  try\n    a()\n    b()\n  finally\n    c()\n  end try\n"
      input should formatStablyTo(expected, withBraces(Construct.Try -> ForceEnd))
    }

    "be written after an if that is the body of a case" in {
      val input =
        "def f =\n  x match\n    case 1 =>\n      if c then\n        a()\n        b()\n      else\n        d()\n    case _ =>\n      b\n"

      val expected =
        "def f =\n  x match\n    case 1 =>\n      if c then\n        a()\n        b()\n      else\n        d()\n      end if\n    case _ =>\n      b\n"

      input should formatStablyTo(expected, withBraces(Construct.If -> ForceEnd, Construct.Match -> ForceIndent))
    }

    "be written after an if that is the body of a braceless lambda argument" in {
      val input = "val g =\n  xs.map: x =>\n    if c then\n      a()\n      b()\n    else\n      d()\n"

      val expected = "val g =\n  xs.map: x =>\n    if c then\n      a()\n      b()\n    else\n      d()\n    end if\n"

      input should
      formatStablyTo(expected, withBraces(Construct.If -> ForceEnd, Construct.LambdaArgument -> ForceIndent))
    }

    "be written after an if that is a branch of another if" in {
      val input = "def f =\n  if a then\n    if b then\n      x()\n      y()\n    else\n      z()\n  else\n    w()\n"

      val expected =
        "def f =\n  if a then\n    if b then\n      x()\n      y()\n    else\n      z()\n    end if\n  else\n    w()\n  end if\n"

      input should formatStablyTo(expected, withBraces(Construct.If -> ForceEnd))
    }

    "be written after a match that is the body of a for loop" in {
      val input    = "def f =\n  for x <- xs do\n    x match\n      case 1 => a\n      case _ => b\n"
      val expected = "def f =\n  for x <- xs do\n    x match\n      case 1 => a\n      case _ => b\n    end match\n"
      input should formatStablyTo(expected, withBraces(Construct.Match -> ForceEnd))
    }

    "be written after a match that is the body of a while loop" in {
      val input    = "def f =\n  while c do\n    x match\n      case 1 => a\n      case _ => b\n"
      val expected = "def f =\n  while c do\n    x match\n      case 1 => a\n      case _ => b\n    end match\n"
      input should formatStablyTo(expected, withBraces(Construct.Match -> ForceEnd, Construct.While -> ForceIndent))
    }

    "be written after an if in braces that lose them, in one run" in {
      val input    = "def f = {\n  if c then\n    a()\n    b()\n  else\n    d()\n}\n"
      val expected = "def f =\n  if c then\n    a()\n    b()\n  else\n    d()\n  end if\n"
      input should formatStablyTo(expected, withBraces(Construct.If -> ForceEnd, Construct.Def -> ForceIndent))
    }

    "be written after a match in braces that lose them, in one run" in {
      val input    = "val v = {\n  x match\n    case 1 => a\n    case _ => b\n}\n"
      val expected = "val v =\n  x match\n    case 1 => a\n    case _ => b\n  end match\n"
      input should formatStablyTo(expected, withBraces(Construct.Match -> ForceEnd, Construct.Val -> ForceIndent))
    }

    "be written after an if in braces that lose them in a case, in one run" in {
      val input =
        "def f =\n  x match\n    case 1 => {\n      if c then\n        a()\n        b()\n      else\n        d()\n    }\n    case _ =>\n      b\n"

      val expected =
        "def f =\n  x match\n    case 1 =>\n      if c then\n        a()\n        b()\n      else\n        d()\n      end if\n    case _ =>\n      b\n"

      input should formatStablyTo(expected, withBraces(Construct.If -> ForceEnd, Construct.Match -> ForceIndent))
    }

    "be written once after an if with an else if" in {
      val input = "def f =\n  if a then\n    x()\n    y()\n  else if b then\n    z()\n    w()\n  else\n    v()\n"

      val expected =
        "def f =\n  if a then\n    x()\n    y()\n  else if b then\n    z()\n    w()\n  else\n    v()\n  end if\n"

      input should formatStablyTo(expected, withBraces(Construct.If -> ForceEnd))
    }

    "be written after a for yield that is the body of a def" in {
      val input    = "def f =\n  for\n    x <- xs\n    y <- ys\n  yield\n    g(x)\n    h(y)\n"
      val expected = "def f =\n  for\n    x <- xs\n    y <- ys\n  yield\n    g(x)\n    h(y)\n  end for\n"
      input should formatStablyTo(expected, withBraces(Construct.ForYield -> ForceEnd))
    }

    "be written after an anonymous class that is the body of a val" in {
      val input    = "val v =\n  new A:\n    def a = 1\n    def b = 2\n"
      val expected = "val v =\n  new A:\n    def a = 1\n    def b = 2\n  end new\n"
      input should formatStablyTo(expected, withBraces(Construct.NewAnonymous -> ForceEnd))
    }

    "be kept, not doubled, when the source has it" in {
      val input    = "def f =\n  if c then\n    a()\n    b()\n  else\n    d()\n  end if\n"
      val expected = input
      input should formatStablyTo(expected, withBraces(Construct.If -> ForceEnd))
    }

    "not be written after a body that keeps its braces" in {
      val input = "def f = {\n  if c then\n    a()\n    b()\n  else\n    d()\n}\n"

      val expected = input

      val config = withBraces(Construct.If -> ForceEnd)
      val keep   = config.copy(braces = config.braces.copy(singleExpressions = Map(Construct.Def -> Keep)))

      input should formatStablyTo(expected, keep)
    }

    "not be written after a body on one line" in {
      val input    = "def f =\n  if c then a() else d()\n"
      val expected = input
      input should formatStablyTo(expected, withBraces(Construct.If -> ForceEnd))
    }

    "not be written after a body in parentheses" in {
      val input    = "def f =\n  (x match\n    case 1 => a\n    case _ => b\n  )\n"
      val expected = Dixtra.format(input, withBraces(Construct.Match -> ForceIndent)).getOrElse("")
      input should formatTo(expected, withBraces(Construct.Match -> ForceEnd))
    }

    "not be written after an argument" in {
      val input    = "val r = f(x match\n  case 1 => a\n  case _ => b\n)\n"
      val expected = Dixtra.format(input, withBraces(Construct.Match -> ForceIndent)).getOrElse("")
      input should formatTo(expected, withBraces(Construct.Match -> ForceEnd))
    }

    "be removed with force-indent" in {
      val input    = "def f =\n  if c then\n    a()\n    b()\n  else\n    d()\n  end if\n"
      val expected = "def f =\n  if c then\n    a()\n    b()\n  else\n    d()\n"
      input should formatStablyTo(expected, withBraces(Construct.If -> ForceIndent))
    }

  }

  "the braces of a construct set to keep" should {

    "stay in a for loop written with them" in {
      val input =
        """def f(): Unit =
          |  for x <- xs do {
          |    a(x)
          |    b(x)
          |  }
          |""".stripMargin

      input should formatStablyTo(input, withBraces(Construct.For -> Keep))
    }

    "stay in an if/else written with them" in {
      val input =
        """def f =
          |  if c then {
          |    a()
          |  } else {
          |    b()
          |  }
          |""".stripMargin

      input should formatStablyTo(input, withBraces(Construct.If -> Keep))
    }

    "be added to the other branch of a mixed if/else" in {
      val input =
        """def f =
          |  if c then {
          |    a()
          |  } else b()
          |""".stripMargin

      val expected =
        """def f =
          |  if c then {
          |    a()
          |  } else {
          |    b()
          |  }
          |""".stripMargin

      input should formatStablyTo(expected, withBraces(Construct.If -> Keep))
    }

    "stay in an if/else written in the parenthesised form" in {
      val input =
        """def f =
          |  if (c) {
          |    a()
          |  } else {
          |    b()
          |  }
          |""".stripMargin

      input should formatStablyTo(input, withBraces(Construct.If -> Keep))
    }

    "not be added to an if written without them" in {
      val input =
        """def f =
          |  if c then
          |    a()
          |  else
          |    b()
          |""".stripMargin

      input should formatStablyTo(input, withBraces(Construct.If -> Keep))
    }

    "not be added to a while written without them" in {
      val input =
        """def f(): Unit =
          |  while c do
          |    step()
          |    more()
          |""".stripMargin

      input should formatStablyTo(input, withBraces(Construct.While -> Keep))
    }

    "not be added to a loop written without them" in {
      val input =
        """def f(): Unit =
          |  for x <- xs do
          |    a(x)
          |    b(x)
          |""".stripMargin

      input should formatStablyTo(input, withBraces(Construct.For -> Keep))
    }

    "stay in a for-comprehension written with them" in {
      val input =
        """def f =
          |  for x <- xs yield {
          |    a(x)
          |    b(x)
          |  }
          |""".stripMargin

      val expected =
        """def f =
          |  for
          |    x <- xs
          |  yield {
          |    a(x)
          |    b(x)
          |  }
          |""".stripMargin

      input should formatStablyTo(expected, withBraces(Construct.ForYield -> Keep))
    }

    "stay in a while loop written with them" in {
      val input =
        """def f(): Unit =
          |  while c do {
          |    step()
          |    more()
          |  }
          |""".stripMargin

      input should formatStablyTo(input, withBraces(Construct.While -> Keep))
    }

  }

  "the braces around a single-expression body (braces.single-expr)" should {

    // A lambda with statements as the only expression of a braced body: Scala 2 needs the braces (tapir
    // core/internal/package.scala, recoverErrors2)
    val bracedLambda =
      """def f: Int => Int = {
        |  x =>
        |    val y = x
        |    y + 1
        |}
        |""".stripMargin

    val bracelessLambda =
      """def f: Int => Int =
        |  x =>
        |    val y = x
        |    y + 1
        |""".stripMargin

    "be removed by default, as before the setting" in {
      bracedLambda should formatTo(bracelessLambda)
    }

    "be kept as written with keep" in {
      bracedLambda should formatStablyTo(bracedLambda, withSingleExpr(Construct.Def -> Keep))
    }

    "not be added with keep" in {
      bracelessLambda should formatTo(bracelessLambda, withSingleExpr(Construct.Def -> Keep))
    }

    "be added to a body over several lines with force-braces" in {
      bracelessLambda should formatStablyTo(bracedLambda, withSingleExpr(Construct.Def -> ForceBraces))
    }

    "not be added to a body on one line with force-braces" in {
      val input = "def f = compute(x)\n"
      input should formatTo(input, withSingleExpr(Construct.Def -> ForceBraces))
    }

    "be removed with force-indent" in {
      bracedLambda should formatTo(bracelessLambda, withSingleExpr(Construct.Def -> ForceIndent))
    }

    "keep the curried header of the tapir case, and its braces, with keep" in {
      val input =
        """def recover(f: Int => Int): Int => Int => Int = {
          |  implicit monad => t =>
          |    val y = f(t)
          |    y + monad
          |}
          |""".stripMargin

      val expected = Right((Some("def recover(f: Int => Int): Int => Int => Int = {"), Some("}")))

      val actual =
        Dixtra
          .format(input, withSingleExpr(Construct.Def -> Keep))
          .map(_.linesIterator.toList)
          .map(lines => (lines.headOption, lines.lastOption))

      actual shouldBe expected
    }

    "follow the setting of a val" in {
      val input =
        """val f: Int => Int = {
          |  x =>
          |    val y = x
          |    y + 1
          |}
          |""".stripMargin

      input should formatStablyTo(input, withSingleExpr(Construct.Val -> Keep))
    }

    "not change a body of several statements, which follows its construct" in {
      val input    = "def f = {\n  val a = 1\n  a + 1\n}\n"
      val expected = "def f =\n  val a = 1\n  a + 1\n"
      input should formatTo(expected, withSingleExpr(Construct.Def -> Keep))
    }

  }

}
