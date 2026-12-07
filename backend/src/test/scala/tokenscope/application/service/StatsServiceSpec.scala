package tokenscope.application.service

import java.time.Instant
import tokenscope.application.repository.RepositoryFixtures.*
import tokenscope.domain.error.AppError
import tokenscope.domain.model.*
import tokenscope.infrastructure.persistence.memory.MemoryRepositorySpec
import zio.test.*

object StatsServiceSpec extends ZIOSpecDefault:
  def spec = suite("StatsService")(
    test("applies the same explicit limit to all analytics and export without truncating") {
      val filter = RequestFilters()
      val first = request("first")
      val second = request("second").copy(occurredAt = now.plusSeconds(1))
      val expected = Left(AppError.AnalyticsLimitExceeded(1))
      for
        repo <- seed
        service <- zio.ZIO.service[StatsService]
        _ <- repo.create(first)
        exactly <- service.report(userId, filter)
        _ <- repo.create(second)
        report <- service.report(userId, filter).either
        top <- service.top(userId, filter, RankingMetric.RequestCount, 1).either
        projects <- service.projects(userId, filter).either
        csv <- service.exportRows(userId, filter).either
      yield assertTrue(
        exactly.summary.requestCount == 1,
        report == expected,
        top == expected,
        projects == expected,
        csv == expected
      )
    }.provideLayer(MemoryRepositorySpec.repositories >+> StatsService.withLimit(1)),
    test("includes daily buckets up to but not including a UTC midnight upper bound") {
      val from = Instant.parse("2026-12-03T22:00:00Z")
      val to = Instant.parse("2026-12-05T00:00:00Z")
      for
        repo <- seed
        _ <- repo.create(request("utc"))
        service <- zio.ZIO.service[StatsService]
        report <- service.report(userId, RequestFilters(from = Some(from), to = Some(to)))
      yield assertTrue(
        report.daily.map(_.date.toString) == List("2026-12-03", "2026-12-04"),
        report.daily.map(_.requestCount) == List(0L, 1L)
      )
    }.provideLayer(MemoryRepositorySpec.repositories >+> StatsService.layer),
    test("E: reports from concurrent snapshots agree internally and final totals are exact") {
      val count = 100
      val price = ModelPricing(BigDecimal("1"), BigDecimal("2"), None, None)
      val cost = BigDecimal("0.000020000000")
      for
        repo <- seed
        service <- zio.ZIO.service[StatsService]
        reports <- simultaneous((0 until count).toList) { n =>
          val status = if n % 2 == 0 then RequestStatus.Success else RequestStatus.Error
          service
            .report(userId, RequestFilters())
            .zipPar(
              repo.create(
                request(n.toString)
                  .copy(status = status, pricing = Some(price), costUsd = Some(cost))
              )
            )
            .map(_._1)
        }
        finalReport <- service.report(userId, RequestFilters())
      yield assertTrue(
        reports.forall { report =>
          val summary = report.summary
          summary.successfulRequests + summary.failedRequests == summary.requestCount &&
          summary.tokens.total == summary.tokens.inputTokens + summary.tokens.outputTokens +
            summary.tokens.cacheReadTokens + summary.tokens.cacheWriteTokens &&
            summary.requestsWithCost <= summary.requestsWithUsage &&
            summary.requestsWithUsage <= summary.requestCount &&
            report.daily.map(_.requestCount).sum == summary.requestCount &&
            report.byModel.map(_.metrics.requestCount).sum == summary.requestCount &&
            report.byProvider.map(_.metrics.knownCostUsd).sum == summary.knownCostUsd
        },
        finalReport.summary.requestCount == count,
        finalReport.summary.tokens.total == BigInt(1500),
        finalReport.summary.successfulRequests == 50,
        finalReport.summary.failedRequests == 50,
        finalReport.summary.knownCostUsd == BigDecimal("0.002000000000")
      )
    }.provideLayer(MemoryRepositorySpec.repositories >+> StatsService.layer)
  )
