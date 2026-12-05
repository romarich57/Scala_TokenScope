package tokenscope.domain.pricing

import scala.math.BigDecimal.RoundingMode.HALF_UP
import tokenscope.domain.RequestViewFixtures.pricing
import tokenscope.domain.model.{ModelPricing, TokenUsage}
import zio.test.*

object CostCalculatorSpec extends ZIOSpecDefault:
  private val usage = TokenUsage(1200, 350, 0, 0)
  private val tokens = Gen.long(0L, 1000000L)
  private val price =
    Gen.long(0L, 10000000000L).map(units => BigDecimal(units) / BigDecimal(100000000L))
  private val usages = for
    in <- tokens
    out <- tokens
    read <- tokens
    write <- tokens
  yield TokenUsage(in, out, read, write)
  private val prices = for
    in <- price
    out <- price
    read <- price
    write <- price
  yield (in, out, read, write)

  private def cost(tokens: TokenUsage, prices: ModelPricing): Option[BigDecimal] =
    CostCalculator.computeCost(Some(tokens), Some(prices))

  def spec = suite("CostCalculator")(
    test("calculates a known base cost even without cache prices when cache counters are zero") {
      assertTrue(cost(usage, pricing).map(_.bigDecimal.toPlainString).contains("0.005200000000"))
    },
    test("distinguishes known zero from unknown usage and unknown prices") {
      val zero = BigDecimal(0L)
      val free = ModelPricing(zero, zero, Some(zero), Some(zero))
      assertTrue(
        cost(TokenUsage(0, 0, 0, 0), pricing).contains(zero),
        cost(TokenUsage(1200, 350, 42, 17), free).contains(zero),
        CostCalculator.computeCost(Some(usage), None).isEmpty,
        CostCalculator.computeCost(None, Some(free)).isEmpty
      )
    },
    test("charges all four disjoint token counts at their own prices") {
      val prices = ModelPricing(
        BigDecimal("4"),
        BigDecimal("20"),
        Some(BigDecimal("0.20")),
        Some(BigDecimal("8"))
      )
      assertTrue(
        cost(TokenUsage(1000, 500, 10000, 2000), prices).contains(BigDecimal("0.032000000000"))
      )
    },
    test("requires each corresponding cache price only for nonzero cache counts") {
      val readsOnly = pricing.copy(cacheReadPricePerMillion = Some(BigDecimal("0.2")))
      assertTrue(
        cost(usage.copy(cacheReadTokens = 1), pricing).isEmpty,
        cost(usage.copy(cacheWriteTokens = 1), pricing).isEmpty,
        cost(usage.copy(cacheReadTokens = 1), readsOnly).contains(BigDecimal("0.005200200000")),
        cost(usage.copy(cacheReadTokens = 1, cacheWriteTokens = 1), readsOnly).isEmpty
      )
    },
    test("rounds once after summing and rounds a half up at the twelfth decimal") {
      val belowHalf = ModelPricing(BigDecimal("0.00000049"), BigDecimal("0.00000049"), None, None)
      val atHalf = belowHalf.copy(inputPricePerMillion = BigDecimal("0.00000050"))
      assertTrue(
        cost(TokenUsage(1, 0, 0, 0), belowHalf).contains(BigDecimal("0.000000000000")),
        cost(TokenUsage(1, 1, 0, 0), belowHalf).contains(BigDecimal("0.000000000001")),
        cost(TokenUsage(1, 0, 0, 0), atHalf).contains(BigDecimal("0.000000000001"))
      )
    },
    test("retains all significant digits for a Long counter and a maximum-precision price") {
      val prices = pricing.copy(inputPricePerMillion = BigDecimal("9999999999.12345678"))
      assertTrue(
        cost(TokenUsage(Long.MaxValue, 0, 0, 0), prices)
          .map(_.bigDecimal.toPlainString)
          .contains("92233720360463073845557.356141754121")
      )
    },
    test("recalculates a changed usage with the historical prices explicitly supplied") {
      val edited = usage.copy(outputTokens = 500)
      val updatedPricing = pricing.copy(outputPricePerMillion = BigDecimal("10"))
      assertTrue(
        cost(edited, pricing).contains(BigDecimal("0.006400000000")),
        cost(edited, updatedPricing).contains(BigDecimal("0.007400000000"))
      )
    },
    test("cost is nonnegative and equals the rounded sum of four terms") {
      check(usages, prices) { (usage, rates) =>
        val (in, out, read, write) = rates
        val prices = ModelPricing(in, out, Some(read), Some(write))
        val million = BigDecimal(1000000L)
        val expected = (
          BigDecimal(usage.inputTokens) * in / million +
            BigDecimal(usage.outputTokens) * out / million +
            BigDecimal(usage.cacheReadTokens) * read / million +
            BigDecimal(usage.cacheWriteTokens) * write / million
        ).setScale(12, HALF_UP)
        val calculated = cost(usage, prices)
        assertTrue(calculated.exists(_ >= 0), calculated.contains(expected))
      }
    }
  )
