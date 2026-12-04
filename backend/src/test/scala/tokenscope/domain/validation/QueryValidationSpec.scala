package tokenscope.domain.validation

import tokenscope.domain.RequestViewFixtures.*
import tokenscope.domain.model.*
import zio.test.*

object QueryValidationSpec extends ZIOSpecDefault:
  def spec = suite("QueryValidation")(
    test("defaults to most recent requests, twenty per page, with no filters") {
      assertTrue(
        QueryValidation.pagination(PageInput()) == Right(
          PageRequest(1, 20, SortField.OccurredAt, SortOrder.Desc)
        ),
        QueryValidation.filters(FilterInput()) == Right(RequestFilters())
      )
    },
    test("validates every filter and allows imported sources in reads") {
      val raw = FilterInput(
        Some(projectId.value.toString),
        Some(providerId.value.toString),
        Some(modelId.value.toString),
        Some("ERROR"),
        Some("CODEX"),
        Some(date.toString),
        Some(date.plusSeconds(1).toString)
      )
      assertTrue(
        QueryValidation.filters(raw) == Right(
          RequestFilters(
            Some(projectId),
            Some(providerId),
            Some(modelId),
            Some(RequestStatus.Error),
            Some(RequestSource.Codex),
            Some(date),
            Some(date.plusSeconds(1))
          )
        ),
        QueryValidation.filters(raw.copy(providerId = Some("no"))).left.map(_.field) == Left(
          "providerId"
        ),
        QueryValidation.filters(raw.copy(source = Some("no"))).left.map(_.field) == Left("source"),
        QueryValidation.filters(raw.copy(status = Some("no"))).left.map(_.field) == Left("status")
      )
    },
    test("rejects equal or reversed time bounds and accepts a single bound") {
      val raw = FilterInput(from = Some(date.toString), to = Some(date.toString))
      assertTrue(
        QueryValidation.filters(raw).left.map(_.field) == Left("to"),
        QueryValidation
          .filters(raw.copy(to = Some(date.minusNanos(1).toString)))
          .left
          .map(_.field) == Left("to"),
        QueryValidation.filters(raw.copy(to = None)).map(_.from) == Right(Some(date))
      )
    },
    test("bounds pagination and rejects unsupported sort fields and directions") {
      assertTrue(
        QueryValidation.pagination(
          PageInput(Some("2"), Some("100"), Some("latency"), Some("asc"))
        ) ==
          Right(PageRequest(2, 100, SortField.Latency, SortOrder.Asc)),
        QueryValidation.pagination(PageInput(page = Some("0"))).left.map(_.field) == Left("page"),
        QueryValidation.pagination(PageInput(limit = Some("101"))).left.map(_.field) == Left(
          "limit"
        ),
        QueryValidation.pagination(PageInput(sort = Some("unknown"))).left.map(_.field) == Left(
          "sort"
        ),
        QueryValidation.pagination(PageInput(order = Some("ASC"))).left.map(_.field) == Left(
          "order"
        )
      )
    },
    test("top rankings require a supported metric and size between one and a hundred") {
      val metric = Some("totalCost")
      assertTrue(
        QueryValidation.top(metric, Some("1")) == Right(TopQuery(RankingMetric.TotalCost, 1)),
        QueryValidation.top(metric, Some("100")) == Right(TopQuery(RankingMetric.TotalCost, 100)),
        QueryValidation.top(metric, Some("101")).left.map(_.field) == Left("n"),
        QueryValidation.top(metric, Some("0")).left.map(_.field) == Left("n"),
        QueryValidation.top(metric, None).left.map(_.field) == Left("n"),
        QueryValidation.top(Some("invalid"), Some("1")).left.map(_.field) == Left("metric")
      )
    }
  )
