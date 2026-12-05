package tokenscope.domain.analytics

import java.time.{Instant, LocalDate}
import tokenscope.domain.RequestViewFixtures.*
import tokenscope.domain.model.*
import tokenscope.domain.pricing.CostCalculator
import zio.test.{ZIOSpecDefault, assertTrue}

object StatsCalculatorSpec extends ZIOSpecDefault:
  private def priced(key: String, input: Long, output: Long, latency: Long): RequestView =
    val usage = Some(TokenUsage(input, output, 0, 0))
    val cost = CostCalculator.computeCost(usage, Some(pricing))
    view(key, usage = usage, cost = cost, latency = Some(latency))

  def spec = suite("Summary and daily series")(
    test("matches the PRD scenario with two known usages and a failed request") {
      val rows = List(
        priced("A", 1000, 200, 200),
        priced("B", 2000, 300, 400),
        view("C", latency = Some(600), status = RequestStatus.Error)
      )
      val result = StatsCalculator.summary(rows)
      assertTrue(
        result.requestCount == 3,
        result.requestsWithUsage == 2,
        result.requestsWithCost == 2,
        result.requestsWithLatency == 3,
        result.tokens == TokenTotals(3000, 500, 0, 0),
        result.tokens.total == BigInt(3500),
        result.knownCostUsd.bigDecimal.toPlainString == "0.010000000000",
        result.averageLatencyMs.contains(BigDecimal("400.00")),
        result.successfulRequests == 2,
        result.failedRequests == 1,
        result.successRatePercent.contains(BigDecimal("66.67"))
      )
    },
    test("reports an empty snapshot with zero totals and unavailable averages and rate") {
      assertTrue(
        StatsCalculator.summary(Nil) == Summary(
          0,
          0,
          0,
          0,
          TokenTotals(0, 0, 0, 0),
          BigDecimal(0L),
          None,
          0,
          0,
          None
        ),
        DailySeries.compute(Nil, None).isEmpty
      )
    },
    test("counts cache tokens and known zero cost on a failed request with missing latency") {
      val row = view(
        "known-free",
        Some(TokenUsage(1, 2, 3, 4)),
        Some(BigDecimal(0L)),
        status = RequestStatus.Error
      )
      val result = StatsCalculator.summary(List(row))
      assertTrue(
        result.requestCount == 1,
        result.tokens == TokenTotals(1, 2, 3, 4),
        result.requestsWithCost == 1,
        result.requestsWithLatency == 0,
        result.averageLatencyMs.isEmpty,
        result.failedRequests == 1,
        result.successRatePercent.contains(BigDecimal(0L))
      )
    },
    test(
      "sums precise costs and large token counters without overflow; ignores unknown latencies"
    ) {
      val usage = Some(TokenUsage(Long.MaxValue, 0, 0, 0))
      val rows = List(
        view("a", usage, Some(BigDecimal("0.000000000001")), Some(Long.MaxValue)),
        view("b", usage, Some(BigDecimal("0.123456789012")), Some(Long.MaxValue - 1)),
        view("c", latency = Some(Long.MaxValue)),
        view("d")
      )
      val result = StatsCalculator.summary(rows)
      assertTrue(
        result.tokens.total == BigInt("18446744073709551614"),
        result.knownCostUsd.bigDecimal.toPlainString == "0.123456789013",
        result.averageLatencyMs.map(_.bigDecimal.toPlainString).contains("9223372036854775806.67"),
        result.requestsWithLatency == 3
      )
    },
    test("groups filtered rows by UTC calendar day, fills gaps and orders by date") {
      val first = LocalDate.parse("2026-12-03")
      val last = first.plusDays(2)
      val start = Instant.parse("2026-12-03T00:00:00Z")
      val end = Instant.parse("2026-12-06T00:00:00Z")
      val filters = RequestFilters(from = Some(start), to = Some(end))
      val rows = List(
        view(
          "late",
          usage = Some(TokenUsage(0, 1, 2, 3)),
          at = Instant.parse("2026-12-06T00:15:00+01:00")
        ),
        view("end", at = end),
        view(
          "first-known",
          usage = Some(TokenUsage(1, 2, 0, 0)),
          cost = Some(BigDecimal("0.250000000000")),
          at = start
        ),
        view("first-unknown", at = start.plusSeconds(1))
      )
      val result = DailySeries.compute(rows.filter(filters.matches), Some(first -> last))
      assertTrue(
        result == List(
          DailyPoint(first, 2, TokenTotals(1, 2, 0, 0), BigDecimal("0.250000000000")),
          DailyPoint(first.plusDays(1), 0, TokenTotals(0, 0, 0, 0), BigDecimal(0L)),
          DailyPoint(last, 1, TokenTotals(0, 1, 2, 3), BigDecimal(0L))
        )
      )
    },
    test("pads at most 366 UTC dates and only returns observed dates for larger ranges") {
      val first = LocalDate.parse("2026-01-01")
      val rows = List(view("observed"))
      assertTrue(
        DailySeries.compute(Nil, Some(first -> first)).map(_.requestCount) == List(0L),
        DailySeries.compute(rows, Some(first -> first.plusDays(365))).size == 366,
        DailySeries.compute(rows, Some(first -> first.plusDays(366))) == DailySeries.compute(
          rows,
          None
        )
      )
    }
  )
