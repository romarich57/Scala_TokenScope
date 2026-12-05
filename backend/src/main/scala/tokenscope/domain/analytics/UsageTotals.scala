package tokenscope.domain.analytics

import java.math.RoundingMode.HALF_UP
import tokenscope.domain.model.AIRequest

/** Running totals shared by the summary, the breakdowns and the per-project statistics. */
private[analytics] final case class UsageTotals(
    requestCount: Long,
    requestsWithUsage: Long,
    requestsWithCost: Long,
    tokens: TokenTotals,
    knownCostUsd: BigDecimal
):
  def add(request: AIRequest): UsageTotals =
    // A row's counters fit in Long, but a report may sum many valid rows.
    val nextTokens = request.usage.fold(tokens)(usage =>
      TokenTotals(
        tokens.inputTokens + usage.inputTokens,
        tokens.outputTokens + usage.outputTokens,
        tokens.cacheReadTokens + usage.cacheReadTokens,
        tokens.cacheWriteTokens + usage.cacheWriteTokens
      )
    )
    copy(
      requestCount = requestCount + 1,
      requestsWithUsage = requestsWithUsage + request.usage.size,
      requestsWithCost = requestsWithCost + request.costUsd.size,
      tokens = nextTokens,
      knownCostUsd = request.costUsd.fold(knownCostUsd)(DecimalStats.add(knownCostUsd, _))
    )

private[analytics] object UsageTotals:
  val empty: UsageTotals = UsageTotals(0, 0, 0, TokenTotals(0, 0, 0, 0), BigDecimal(0L))

/** Exact decimal arithmetic; only displayed ratios are rounded, to 2 decimals. */
private[analytics] object DecimalStats:
  def add(left: BigDecimal, right: BigDecimal): BigDecimal =
    BigDecimal.exact(left.bigDecimal.add(right.bigDecimal))

  def ratio(numerator: BigDecimal, denominator: Long): Option[BigDecimal] =
    Option.when(denominator > 0)(divide(numerator, denominator))

  def divide(numerator: BigDecimal, denominator: Long): BigDecimal =
    BigDecimal.exact(numerator.bigDecimal.divide(BigDecimal(denominator).bigDecimal, 2, HALF_UP))
