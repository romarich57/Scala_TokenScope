package tokenscope.domain.validation

import tokenscope.domain.error.AppError.Validation
import tokenscope.domain.model.*
import FieldParsers.{instant, optional, uuid}

final case class FilterInput(
    projectId: Option[String] = None,
    providerId: Option[String] = None,
    modelId: Option[String] = None,
    status: Option[String] = None,
    source: Option[String] = None,
    from: Option[String] = None,
    to: Option[String] = None
)

final case class PageInput(
    page: Option[String] = None,
    limit: Option[String] = None,
    sort: Option[String] = None,
    order: Option[String] = None
)

final case class TopQuery(metric: RankingMetric, n: Int)

/** Validation of the query parameters shared by history, statistics and export. */
object QueryValidation:
  private val defaultPageSize = 20
  private val maxPageSize = 100
  private val maxRankingSize = 100

  def filters(raw: FilterInput): Either[Validation, RequestFilters] =
    for
      project <- optional(raw.projectId)(uuid("projectId", _)(ProjectId.fromString))
      provider <- optional(raw.providerId)(uuid("providerId", _)(ProviderId.fromString))
      model <- optional(raw.modelId)(uuid("modelId", _)(ModelId.fromString))
      status <- optional(raw.status)(s =>
        RequestStatus
          .fromWire(s)
          .toRight[Validation](Validation("status", "Unknown request status"))
      )
      source <- optional(raw.source)(s =>
        RequestSource
          .fromWire(s)
          .toRight[Validation](Validation("source", "Unknown request source"))
      )
      from <- optional(raw.from)(instant("from", _))
      to <- optional(raw.to)(instant("to", _))
      // The period is [from, to): equal bounds would select nothing, so they are rejected too.
      _ <- Either.cond[Validation, Unit](
        from.forall(start => to.forall(start.isBefore)),
        (),
        Validation("to", "Must be after from")
      )
    yield RequestFilters(project, provider, model, status, source, from, to)

  def pagination(raw: PageInput): Either[Validation, PageRequest] =
    for
      page <- optional(raw.page)(boundedInt("page", _, Int.MaxValue))
      limit <- optional(raw.limit)(boundedInt("limit", _, maxPageSize))
      sort <- optional(raw.sort)(s =>
        SortField.fromWire(s).toRight[Validation](Validation("sort", "Unknown sort field"))
      )
      order <- optional(raw.order)(s =>
        SortOrder.fromWire(s).toRight[Validation](Validation("order", "Unknown sort order"))
      )
    yield PageRequest(
      page.getOrElse(1),
      limit.getOrElse(defaultPageSize),
      sort.getOrElse(SortField.OccurredAt),
      order.getOrElse(SortOrder.Desc)
    )

  def top(metric: Option[String], n: Option[String]): Either[Validation, TopQuery] =
    for
      ranking <- metric
        .flatMap(RankingMetric.fromWire)
        .toRight[Validation](Validation("metric", "Expected a supported ranking metric"))
      size <- n
        .toRight[Validation](Validation("n", "Required"))
        .flatMap(boundedInt("n", _, maxRankingSize))
    yield TopQuery(ranking, size)

  private def boundedInt(field: String, raw: String, max: Int): Either[Validation, Int] =
    raw.toIntOption
      .filter(n => n >= 1 && n <= max)
      .toRight[Validation](Validation(field, s"Must be an integer between 1 and $max"))
