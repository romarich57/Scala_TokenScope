package tokenscope.domain.validation

import tokenscope.domain.error.AppError.Validation
import tokenscope.domain.model.{ModelPricing, ProviderId}
import FieldParsers.{amount, optional, uuid}

final case class PricingInput(
    inputPricePerMillion: Option[String] = None,
    outputPricePerMillion: Option[String] = None,
    cacheReadPricePerMillion: Option[String] = None,
    cacheWritePricePerMillion: Option[String] = None
)

final case class ValidModel(
    providerId: ProviderId,
    name: String,
    modelIdentifier: String,
    pricing: Option[ModelPricing]
)

/** Validation of a model and its prices. A model without prices is valid: its costs stay unknown
  * until prices are set.
  */
object ModelValidation:
  def validate(
      providerId: String,
      name: String,
      modelIdentifier: String,
      rawPricing: Option[PricingInput]
  ): Either[Validation, ValidModel] =
    for
      provider <- uuid("providerId", providerId)(ProviderId.fromString)
      validName <- ProjectValidation.validateName("name", name, maxLength = 150)
      identifier <- validateIdentifier("modelIdentifier", modelIdentifier)
      pricing <- validatePricing(rawPricing)
    yield ValidModel(provider, validName, identifier, pricing)

  def validatePricing(raw: Option[PricingInput]): Either[Validation, Option[ModelPricing]] =
    raw match
      case None        => Right(None)
      case Some(input) =>
        for
          in <- optional(input.inputPricePerMillion)(amount("inputPricePerMillion", _))
          out <- optional(input.outputPricePerMillion)(amount("outputPricePerMillion", _))
          read <- optional(input.cacheReadPricePerMillion)(amount("cacheReadPricePerMillion", _))
          write <- optional(input.cacheWritePricePerMillion)(amount("cacheWritePricePerMillion", _))
          pricing <- assemblePricing(in, out, read, write)
        yield pricing

  private def assemblePricing(
      input: Option[BigDecimal],
      output: Option[BigDecimal],
      read: Option[BigDecimal],
      write: Option[BigDecimal]
  ): Either[Validation, Option[ModelPricing]] =
    (input, output) match
      case (Some(i), Some(o)) => Right(Some(ModelPricing(i, o, read, write)))
      case (Some(_), None)    =>
        Left(Validation("outputPricePerMillion", "Required when input price is known"))
      case (None, Some(_)) =>
        Left(Validation("inputPricePerMillion", "Required when output price is known"))
      case (None, None) if read.isDefined =>
        Left(Validation("cacheReadPricePerMillion", "Requires known input and output prices"))
      case (None, None) if write.isDefined =>
        Left(Validation("cacheWritePricePerMillion", "Requires known input and output prices"))
      case (None, None) => Right(None)

  private[validation] def validateIdentifier(
      field: String,
      value: String
  ): Either[Validation, String] =
    val hasSpace = value
      .codePoints()
      .anyMatch(code => Character.isWhitespace(code) || Character.isSpaceChar(code))
    Either.cond(
      value.nonEmpty && ProjectValidation.length(value) <= 200 && !hasSpace,
      value,
      Validation(field, "Must contain between 1 and 200 characters without spaces")
    )
