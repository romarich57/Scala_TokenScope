package tokenscope.domain.model

final case class ModelPricing(
    inputPricePerMillion: BigDecimal,
    outputPricePerMillion: BigDecimal,
    cacheReadPricePerMillion: Option[BigDecimal],
    cacheWritePricePerMillion: Option[BigDecimal]
)
