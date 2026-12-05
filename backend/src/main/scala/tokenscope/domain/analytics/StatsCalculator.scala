package tokenscope.domain.analytics

import tokenscope.domain.model.{AIRequest, RequestStatus, RequestView}

/** The summary of a list of consumptions, computed in a single pass. */
object StatsCalculator:
  /** Counters only include known values: `requestsWithUsage`, `requestsWithCost` and
    * `requestsWithLatency` tell the client how complete each total is. Averages and the success
    * rate are `None` when there is nothing to divide by, rather than zero.
    */
  def summary(views: List[RequestView]): Summary =
    views
      .foldLeft(Accumulator(UsageTotals.empty, 0, 0, 0)) { (acc, view) =>
        acc.add(view.request)
      }
      .toSummary

  private final case class Accumulator(
      usage: UsageTotals,
      latencyTotal: BigInt,
      latencyCount: Long,
      successes: Long
  ):
    def add(request: AIRequest): Accumulator =
      Accumulator(
        usage.add(request),
        request.latencyMs.fold(latencyTotal)(latencyTotal + _),
        latencyCount + request.latencyMs.size,
        successes + (if request.status == RequestStatus.Success then 1 else 0)
      )

    def toSummary: Summary =
      Summary(
        usage.requestCount,
        usage.requestsWithUsage,
        usage.requestsWithCost,
        latencyCount,
        usage.tokens,
        usage.knownCostUsd,
        DecimalStats.ratio(BigDecimal(latencyTotal.toString), latencyCount),
        successes,
        usage.requestCount - successes,
        DecimalStats.ratio(BigDecimal((BigInt(successes) * 100).toString), usage.requestCount)
      )
