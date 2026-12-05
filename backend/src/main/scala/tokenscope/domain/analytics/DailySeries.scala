package tokenscope.domain.analytics

import java.time.LocalDate
import java.time.ZoneOffset.UTC
import java.time.temporal.ChronoUnit.DAYS
import tokenscope.domain.model.RequestView

object DailySeries:
  private val maxFilledDays = 366L

  /** The optional range gives the first and last UTC dates to display, both inclusive. Rows have
    * already been filtered by the caller using the original instant bounds.
    */
  def compute(views: List[RequestView], range: Option[(LocalDate, LocalDate)]): List[DailyPoint] =
    val observed = views.foldLeft(Map.empty[LocalDate, UsageTotals]) { (days, view) =>
      val date = LocalDate.ofInstant(view.request.occurredAt, UTC)
      days.updated(date, days.getOrElse(date, UsageTotals.empty).add(view.request))
    }
    val dates = observed.keySet ++ range.iterator.flatMap { (first, last) =>
      val days = DAYS.between(first, last) + 1
      if days >= 1 && days <= maxFilledDays then
        Iterator.range(0, days.toInt).map(offset => first.plusDays(offset.toLong))
      else Iterator.empty
    }
    dates.toList.sorted.map { date =>
      val totals = observed.getOrElse(date, UsageTotals.empty)
      DailyPoint(date, totals.requestCount, totals.tokens, totals.knownCostUsd)
    }
