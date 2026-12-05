package tokenscope.domain.analytics

import tokenscope.domain.model.{RankingMetric, RequestView}

/** The N models with the highest total tokens, total cost or request count, or with the lowest
  * average latency. Only rows where the metric is known are counted.
  */
object TopN:
  def rank(views: List[RequestView], metric: RankingMetric, n: Int): List[RankingEntry] =
    val sample = sampleFor(metric)
    val candidates = views.groupBy(_.request.modelId).valuesIterator.flatMap { rows =>
      rows.headOption.flatMap { first =>
        val (sum, count) = rows.foldLeft((BigDecimal(0L), 0L)) { case ((sum, count), view) =>
          sample(view).fold((sum, count))(value => (DecimalStats.add(sum, value), count + 1))
        }
        Option.when(count > 0)(
          Candidate(
            ModelKey(first.request.modelId, first.modelIdentifier, first.providerSlug),
            first.modelName,
            sum,
            count
          )
        )
      }
    }
    val order = rankingOrder(metric)
    candidates.toList.sorted(using order).take(n).zipWithIndex.map { (row, index) =>
      RankingEntry(index + 1, row.model, row.name, metricValue(row, metric), row.count)
    }

  private def sampleFor(metric: RankingMetric): RequestView => Option[BigDecimal] =
    metric match
      case RankingMetric.TotalTokens    => _.request.usage.map(usage => BigDecimal(usage.total))
      case RankingMetric.TotalCost      => _.request.costUsd
      case RankingMetric.RequestCount   => _ => Some(BigDecimal(1L))
      case RankingMetric.AverageLatency => _.request.latencyMs.map(BigDecimal(_))

  private def rankingOrder(metric: RankingMetric): Ordering[Candidate] =
    val tieBreak = Ordering.by[Candidate, (String, String)](row =>
      (row.model.identifier, row.model.id.value.toString)
    )
    new Ordering[Candidate]:
      def compare(a: Candidate, b: Candidate): Int =
        val primary = metric match
          case RankingMetric.AverageLatency =>
            // Compare the exact ratios before rounding the displayed averages to two decimals.
            val left = a.sum.bigDecimal.multiply(BigDecimal(b.count).bigDecimal)
            val right = b.sum.bigDecimal.multiply(BigDecimal(a.count).bigDecimal)
            left.compareTo(right)
          case RankingMetric.TotalTokens | RankingMetric.TotalCost | RankingMetric.RequestCount =>
            b.sum.compare(a.sum)
        if primary == 0 then tieBreak.compare(a, b) else primary

  private def metricValue(row: Candidate, metric: RankingMetric): BigDecimal =
    metric match
      case RankingMetric.AverageLatency => DecimalStats.divide(row.sum, row.count)
      case RankingMetric.TotalTokens | RankingMetric.TotalCost | RankingMetric.RequestCount =>
        row.sum

  private final case class Candidate(model: ModelKey, name: String, sum: BigDecimal, count: Long)
