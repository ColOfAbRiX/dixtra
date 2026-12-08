package com.colofabrix.scala.dixtra.cli.config

import com.colofabrix.scala.dixtra.Config
import com.colofabrix.scala.dixtra.cli.config.ConfigInstances.given
import com.colofabrix.scala.dixtra.model.*
import com.typesafe.config.ConfigValueFactory
import org.scalatest.matchers.should.Matchers
import org.scalatest.wordspec.AnyWordSpec
import pureconfig.*

/**
 * The pureconfig readers and writers of the configuration.
 */
class ConfigInstancesSpec extends AnyWordSpec with Matchers {

  "a keyed setting" should {

    "be written as the key of its case" in {
      val expected = ConfigValueFactory.fromAnyRef("never")
      val actual   = ConfigWriter[TrailingCommas].to(TrailingCommas.Never)
      actual shouldBe expected
    }

    "be read from the key of its case" in {
      val input    = "trailing = always"
      val expected = Right(TrailingCommas.Always)

      val actual =
        ConfigSource
          .string(input)
          .at("trailing")
          .load[TrailingCommas]

      actual shouldBe expected
    }

    "reject an unknown key, naming the expected ones" in {
      val input    = "trailing = sometimes"
      val expected = Left(List("Cannot convert 'sometimes' to configuration: expected one of always, never."))

      val actual =
        ConfigSource
          .string(input)
          .at("trailing")
          .load[TrailingCommas]
          .left
          .map(_.toList.map(_.description))

      actual shouldBe expected
    }

  }

  "the configuration" should {

    "read back as written" in {
      val input    = Config.default
      val expected = Right(input)
      
      val actual =
        ConfigSource
          .fromConfig(ConfigWriter[Config].to(input).atKey("dixtra"))
          .at("dixtra")
          .load[Config]
          
      actual shouldBe expected
    }

  }

}
