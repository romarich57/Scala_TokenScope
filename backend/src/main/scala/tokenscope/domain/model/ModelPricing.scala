package tokenscope.domain.model

/** Prices in USD per million tokens. The base prices are both required; a missing cache price is
  * unknown, not free (PRD FR-05). `BigDecimal` keeps decimal prices exact.
  */
final case class ModelPricing(
    inputPricePerMillion: BigDecimal,
    outputPricePerMillion: BigDecimal,
    cacheReadPricePerMillion: Option[BigDecimal],
    cacheWritePricePerMillion: Option[BigDecimal]
)
