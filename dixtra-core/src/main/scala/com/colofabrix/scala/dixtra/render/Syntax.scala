package com.colofabrix.scala.dixtra.render

import scala.meta.*
import scala.meta.tokens.Token

/**
 * Small syntax helpers shared by the renderers.
 */
private[render] object Syntax {

  /**
   * The keyword that opens a parameter or argument clause, followed by a space (`using ` / `implicit `), or the empty
   * string for a plain clause.
   */
  def clauseKeyword(mod: Option[Mod]): String =
    mod match {
      case Some(_: Mod.Using)    => "using "
      case Some(_: Mod.Implicit) => "implicit "
      case _                     => ""
    }

  /**
   * The tokens among `tokens` at depth 0, outside parentheses and brackets.
   */
  def topLevel(tokens: List[Token]): List[Token] =
    val depths =
      tokens.scanLeft(0) { (depth, token) =>
        token match {
          case _: Token.LeftParen | _: Token.LeftBracket   => depth + 1
          case _: Token.RightParen | _: Token.RightBracket => depth - 1
          case _                                           => depth
        }
      }

    tokens
      .zip(depths)
      .collect { case (token, 0) => token }

}
