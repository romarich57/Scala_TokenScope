package tokenscope.api.dto

import tokenscope.application.service.StatsReport
import tokenscope.domain.analytics.{
  DailyPoint,
  GroupMetrics,
  ProjectStatsRow,
  RankingEntry,
  Summary
}
import tokenscope.domain.model.RankingMetric
import zio.schema.{Schema, derived}

/** Token totals are BigInt because a sum of Long counters can exceed the Long range. knownCostUsd
  * only adds the requests whose cost is known; requestsWithCost tells how many they are.
  */
final case class SummaryResponse(
    requestCount: Long,
    requestsWithUsage: Long,
    requestsWithCost: Long,
    requestsWithLatency: Long,
    inputTokens: BigInt,
    outputTokens: BigInt,
    cacheReadTokens: BigInt,
    cacheWriteTokens: BigInt,
    totalTokens: BigInt,
    knownCostUsd: String,
    averageLatencyMs: Option[BigDecimal],
    successfulRequests: Long,
    failedRequests: Long,
    successRatePercent: Option[BigDecimal]
) derives Schema

object SummaryResponse:
  def from(summary: Summary): SummaryResponse =
    val tokens = summary.tokens
    SummaryResponse(
      summary.requestCount,
      summary.requestsWithUsage,
      summary.requestsWithCost,
      summary.requestsWithLatency,
      tokens.inputTokens,
      tokens.outputTokens,
      tokens.cacheReadTokens,
      tokens.cacheWriteTokens,
      tokens.total,
      WireNumbers.cost(summary.knownCostUsd),
      summary.averageLatencyMs,
      summary.successfulRequests,
      summary.failedRequests,
      summary.successRatePercent
    )

final case class DailyResponse(
    date: String,
    requestCount: Long,
    inputTokens: BigInt,
    outputTokens: BigInt,
    cacheReadTokens: BigInt,
    cacheWriteTokens: BigInt,
    totalTokens: BigInt,
    knownCostUsd: String
) derives Schema

object DailyResponse:
  def from(point: DailyPoint): DailyResponse =
    val tokens = point.tokens
    DailyResponse(
      point.date.toString,
      point.requestCount,
      tokens.inputTokens,
      tokens.outputTokens,
      tokens.cacheReadTokens,
      tokens.cacheWriteTokens,
      tokens.total,
      WireNumbers.cost(point.knownCostUsd)
    )

final case class ProviderStatsResponse(
    id: String,
    slug: String,
    name: String,
    requestCount: Long,
    totalTokens: BigInt,
    knownCostUsd: String,
    averageLatencyMs: Option[BigDecimal]
) derives Schema
final case class ModelStatsResponse(
    id: String,
    identifier: String,
    name: String,
    providerSlug: String,
    requestCount: Long,
    totalTokens: BigInt,
    knownCostUsd: String,
    averageLatencyMs: Option[BigDecimal]
) derives Schema
final case class ProjectBreakdownResponse(
    id: String,
    name: String,
    requestCount: Long,
    totalTokens: BigInt,
    knownCostUsd: String,
    averageLatencyMs: Option[BigDecimal]
) derives Schema

final case class StatsResponse(
    summary: SummaryResponse,
    daily: List[DailyResponse],
    byProvider: List[ProviderStatsResponse],
    byModel: List[ModelStatsResponse],
    byProject: List[ProjectBreakdownResponse]
) derives Schema

object StatsResponse:
  def from(report: StatsReport): StatsResponse = StatsResponse(
    SummaryResponse.from(report.summary),
    report.daily.map(DailyResponse.from),
    report.byProvider.map(group =>
      val (count, tokens, cost, latency) = totals(group.metrics)
      ProviderStatsResponse(
        group.key.id.value.toString,
        group.key.slug,
        group.name,
        count,
        tokens,
        cost,
        latency
      )
    ),
    report.byModel.map(group =>
      val (count, tokens, cost, latency) = totals(group.metrics)
      ModelStatsResponse(
        group.key.id.value.toString,
        group.key.identifier,
        group.name,
        group.key.providerSlug,
        count,
        tokens,
        cost,
        latency
      )
    ),
    report.byProject.map(group =>
      val (count, tokens, cost, latency) = totals(group.metrics)
      ProjectBreakdownResponse(group.key.value.toString, group.name, count, tokens, cost, latency)
    )
  )

  private def totals(metrics: GroupMetrics): (Long, BigInt, String, Option[BigDecimal]) =
    (
      metrics.requestCount,
      metrics.totalTokens,
      WireNumbers.cost(metrics.knownCostUsd),
      metrics.averageLatencyMs
    )

final case class RankingResponse(
    rank: Int,
    modelId: String,
    modelIdentifier: String,
    modelName: String,
    providerSlug: String,
    value: String,
    requestCount: Long
) derives Schema
final case class TopResponse(metric: String, n: Int, entries: List[RankingResponse]) derives Schema

object TopResponse:
  def from(metric: RankingMetric, n: Int, ranking: List[RankingEntry]): TopResponse =
    val format = if metric == RankingMetric.TotalCost then WireNumbers.cost else WireNumbers.plain
    TopResponse(
      metric.wire,
      n,
      ranking.map(row =>
        RankingResponse(
          row.rank,
          row.model.id.value.toString,
          row.model.identifier,
          row.modelName,
          row.model.providerSlug,
          format(row.value),
          row.requestCount
        )
      )
    )

final case class ProjectStatsResponse(
    id: String,
    name: String,
    slug: String,
    description: Option[String],
    createdAt: String,
    requestCount: Long,
    totalTokens: BigInt,
    knownCostUsd: String,
    lastRequestAt: Option[String]
) derives Schema

object ProjectStatsResponse:
  def from(row: ProjectStatsRow): ProjectStatsResponse =
    val project = row.project
    ProjectStatsResponse(
      project.id.value.toString,
      project.name,
      project.slug,
      project.description,
      project.createdAt.toString,
      row.requestCount,
      row.totalTokens,
      WireNumbers.cost(row.knownCostUsd),
      row.lastRequestAt.map(_.toString)
    )
