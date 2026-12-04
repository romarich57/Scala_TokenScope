package tokenscope.domain.validation

import java.time.Instant
import tokenscope.domain.RequestViewFixtures.*
import tokenscope.domain.model.{ModelPricing, ProjectId}
import zio.test.*

object CatalogValidationSpec extends ZIOSpecDefault:
  def spec = suite("Field, project and model validation")(
    test(
      "parses canonical UUIDs and ISO-8601 instants; rejects abbreviated IDs and invalid dates"
    ) {
      assertTrue(
        FieldParsers.uuid("id", projectId.value.toString)(ProjectId.fromString) == Right(projectId),
        FieldParsers.uuid("id", "1-1-1-1-1")(ProjectId.fromString).left.map(_.field) == Left("id"),
        FieldParsers.instant("from", "2026-12-04T11:30:00+01:00") == Right(date),
        FieldParsers.instant("to", "2026-02-29T00:00:00Z").isLeft,
        FieldParsers.instant("to", Instant.MAX.toString).isLeft,
        FieldParsers.instant("from", "0001-01-01T00:00:00Z").isRight,
        FieldParsers.instant("to", "9999-12-31T23:59:59.999999999Z").isRight,
        FieldParsers.instant("from", "0000-12-31T23:59:59Z").left.map(_.field) == Left("from"),
        FieldParsers.instant("to", "+10000-01-01T00:00:00Z").left.map(_.field) == Left("to")
      )
    },
    test(
      "parses exact decimals at the storage limit and rejects excessive precision and invalid syntax"
    ) {
      val invalid = List("-1", "oops", "1e2", "0.123456789", "10000000000", "1.101010100")
      assertTrue(
        FieldParsers.amount("price", "9999999999.12345678") == Right(
          BigDecimal("9999999999.12345678")
        ),
        FieldParsers.amount("price", "0") == Right(BigDecimal("0")),
        invalid.forall(FieldParsers.amount("price", _).left.map(_.field) == Left("price"))
      )
    },
    test("validates a nonnegative Long and a positive version at their boundaries") {
      assertTrue(
        FieldParsers.nonNegative("tokens", 0L) == Right(0L),
        FieldParsers.nonNegative("tokens", Long.MaxValue) == Right(Long.MaxValue),
        FieldParsers.nonNegative("tokens", Long.MinValue).isLeft,
        FieldParsers.version(Long.MaxValue.toString) == Right(Long.MaxValue),
        FieldParsers.version("9223372036854775808").isLeft,
        FieldParsers.version("0").isLeft
      )
    },
    test("normalizes the project name and derives a lowercase, accent-free slug") {
      assertTrue(
        ProjectValidation.validate(" Mon Projet IA ! ", None, None) ==
          Right(ValidProject("Mon Projet IA !", "mon-projet-ia", None)),
        ProjectValidation.deriveSlug(" ---  Étude À l'École --- ") == "etude-a-l-ecole",
        ProjectValidation.validate("École", Some("mon-slug"), Some("Info")) ==
          Right(ValidProject("École", "mon-slug", Some("Info")))
      )
    },
    test("rejects invalid names, slugs and descriptions") {
      assertTrue(
        ProjectValidation.validate("   ", None, None).left.map(_.field) == Left("name"),
        ProjectValidation.validate("x" * 101, None, None).left.map(_.field) == Left("name"),
        ProjectValidation.validate("Nom", Some("non--valide"), None).left.map(_.field) == Left(
          "slug"
        ),
        ProjectValidation.validate("Nom", Some("x" * 101), None).left.map(_.field) == Left("slug"),
        ProjectValidation.validate("!", None, None).left.map(_.field) == Left("name"),
        ProjectValidation
          .validate("日本語", None, None)
          .left
          .exists(error => error.field == "name" && error.message.contains("provide a slug")),
        ProjectValidation.validate("日本語", Some("projet-japonais"), None).isRight,
        ProjectValidation.validate("Nom", None, Some("x" * 1001)).left.map(_.field) == Left(
          "description"
        )
      )
    },
    test("validates a technical identifier and distinguishes free prices from unknown prices") {
      val provider = providerId.value.toString
      val free = PricingInput(Some("0"), Some("0"))
      assertTrue(
        ModelValidation.validate(provider, " Nom ", "provider/model", Some(free)) ==
          Right(
            ValidModel(
              providerId,
              "Nom",
              "provider/model",
              Some(ModelPricing(BigDecimal("0"), BigDecimal("0"), None, None))
            )
          ),
        ModelValidation.validatePricing(None) == Right(None),
        ModelValidation.validatePricing(Some(PricingInput())) == Right(None),
        ModelValidation.validate(provider, "Nom", "a b", None).left.map(_.field) == Left(
          "modelIdentifier"
        ),
        ModelValidation.validate(provider, "Nom", "", None).left.map(_.field) == Left(
          "modelIdentifier"
        ),
        ModelValidation.validate(provider, "Nom", "x" * 201, None).left.map(_.field) == Left(
          "modelIdentifier"
        ),
        ModelValidation.validate(provider, "x" * 151, "model", None).left.map(_.field) == Left(
          "name"
        ),
        ModelValidation.validate("bad-id", "Nom", "model", None).left.map(_.field) == Left(
          "providerId"
        )
      )
    },
    test("requires both base prices before accepting any cache price") {
      assertTrue(
        ModelValidation.validatePricing(Some(PricingInput(Some("1")))).left.map(_.field) == Left(
          "outputPricePerMillion"
        ),
        ModelValidation
          .validatePricing(Some(PricingInput(outputPricePerMillion = Some("1"))))
          .left
          .map(_.field) == Left("inputPricePerMillion"),
        ModelValidation
          .validatePricing(Some(PricingInput(cacheReadPricePerMillion = Some("0"))))
          .left
          .map(_.field) == Left("cacheReadPricePerMillion"),
        ModelValidation
          .validatePricing(Some(PricingInput(cacheWritePricePerMillion = Some("0"))))
          .left
          .map(_.field) == Left("cacheWritePricePerMillion"),
        ModelValidation.validatePricing(
          Some(PricingInput(Some("1"), Some("2"), Some("0.1"), Some("2")))
        ) ==
          Right(
            Some(
              ModelPricing(
                BigDecimal("1"),
                BigDecimal("2"),
                Some(BigDecimal("0.1")),
                Some(BigDecimal("2"))
              )
            )
          )
      )
    }
  )
