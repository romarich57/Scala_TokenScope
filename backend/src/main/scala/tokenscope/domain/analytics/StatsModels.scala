package tokenscope.domain.analytics

import java.time.{Instant, LocalDate}
import tokenscope.domain.model.{ModelId, Project, ProviderId}

final case class TokenTotals(
    inputTokens: BigInt,
    outputTokens: BigInt,
    cacheReadTokens: BigInt,
    cacheWriteTokens: BigInt
):
  def total: BigInt = inputTokens + outputTokens + cacheReadTokens + cacheWriteTokens

final case class Summary(
    requestCount: Long,
    requestsWithUsage: Long,
    requestsWithCost: Long,
    requestsWithLatency: Long,
    tokens: TokenTotals,
    knownCostUsd: BigDecimal,
    averageLatencyMs: Option[BigDecimal],
    successfulRequests: Long,
    failedRequests: Long,
    successRatePercent: Option[BigDecimal]
)

final case class DailyPoint(
    date: LocalDate,
    requestCount: Long,
    tokens: TokenTotals,
    knownCostUsd: BigDecimal
)

final case class GroupMetrics(
    requestCount: Long,
    totalTokens: BigInt,
    knownCostUsd: BigDecimal,
    averageLatencyMs: Option[BigDecimal]
)

final case class Breakdown[K](key: K, name: String, metrics: GroupMetrics)
final case class ProviderKey(id: ProviderId, slug: String)
final case class ModelKey(id: ModelId, identifier: String, providerSlug: String)

final case class RankingEntry(
    rank: Int,
    model: ModelKey,
    modelName: String,
    value: BigDecimal,
    requestCount: Long
)

final case class ProjectStatsRow(
    project: Project,
    requestCount: Long,
    totalTokens: BigInt,
    knownCostUsd: BigDecimal,
    lastRequestAt: Option[Instant]
)
