package com.colofabrix.scala.dixtra.render

import org.scalatest.matchers.should.Matchers
import org.scalatest.wordspec.AnyWordSpec
import scala.meta.*

/**
 * The syntax helpers shared by the renderers.
 */
class SyntaxSpec extends AnyWordSpec with Matchers {

  "topLevel" should {

    "keep the tokens outside parentheses and brackets, with the opening ones" in {
      given Dialect = dialects.Scala3

      val input =
        "f(x=>y)=>g[a=>b]"
          .tokenize
          .get
          .toList
          
      val expected = List("", "f", "(", "=>", "g", "[", "")
      val actual   = Syntax.topLevel(input).map(_.text)

      actual shouldBe expected
    }

  }

}
