package tokenscope.domain.pricing

import scala.math.BigDecimal.RoundingMode
import tokenscope.domain.model.{ModelPricing, TokenUsage}

object CostCalculator:
  private val tokensPerMillionScale = 6
  private val costScale = 12

  def computeCost(
      usage: Option[TokenUsage],
      pricing: Option[ModelPricing]
  ): Option[BigDecimal] =
    for
      tokens <- usage
      prices <- pricing
      read <- cacheCharge(tokens.cacheReadTokens, prices.cacheReadPricePerMillion)
      write <- cacheCharge(tokens.cacheWriteTokens, prices.cacheWritePricePerMillion)
    yield
      // Sum the unrounded decimal terms and divide by a power of ten exactly.
      val sum = charge(tokens.inputTokens, prices.inputPricePerMillion)
        .add(charge(tokens.outputTokens, prices.outputPricePerMillion))
        .add(read)
        .add(write)
      BigDecimal
        .exact(sum.movePointLeft(tokensPerMillionScale))
        .setScale(costScale, RoundingMode.HALF_UP)

  private def charge(tokens: Long, price: BigDecimal): java.math.BigDecimal =
    BigDecimal(tokens).bigDecimal.multiply(price.bigDecimal)

  private def cacheCharge(
      tokens: Long,
      price: Option[BigDecimal]
  ): Option[java.math.BigDecimal] =
    if tokens == 0 then Some(BigDecimal(0L).bigDecimal)
    else price.map(charge(tokens, _))
