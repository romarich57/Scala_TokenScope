package tokenscope.api

import tokenscope.domain.error.AppError.Validation
import tokenscope.domain.model.{ModelId, PageRequest, ProviderId, RequestFilters, RequestId}
import tokenscope.domain.validation.{
  FieldParsers,
  FilterInput,
  PageInput,
  QueryValidation,
  TopQuery
}
import zio.schema.{Schema, derived}

/** Query parameters are decoded as strings and validated by the domain, so an invalid value is
  * reported as a VALIDATION_ERROR naming its field instead of a generic codec error.
  */
final case class FilterQuery(
    projectId: Option[String],
    providerId: Option[String],
    modelId: Option[String],
    status: Option[String],
    source: Option[String],
    from: Option[String],
    to: Option[String]
) derives Schema:
  def validated: Either[Validation, RequestFilters] =
    QueryValidation.filters(FilterInput(projectId, providerId, modelId, status, source, from, to))

final case class PagingQuery(
    page: Option[String],
    limit: Option[String],
    sort: Option[String],
    order: Option[String]
) derives Schema:
  def validated: Either[Validation, PageRequest] =
    QueryValidation.pagination(PageInput(page, limit, sort, order))

final case class RankingQuery(metric: Option[String], n: Option[String]) derives Schema:
  def validated: Either[Validation, TopQuery] = QueryValidation.top(metric, n)

/** Path and version parameters, parsed with the same field validators as request bodies. */
object QueryParams:
  def requestId(raw: String): Either[Validation, RequestId] =
    FieldParsers.uuid("id", raw)(RequestId.fromString)

  def modelId(raw: String): Either[Validation, ModelId] =
    FieldParsers.uuid("id", raw)(ModelId.fromString)

  def providerId(raw: Option[String]): Either[Validation, Option[ProviderId]] =
    FieldParsers.optional(raw)(FieldParsers.uuid("providerId", _)(ProviderId.fromString))

  def expectedVersion(raw: String): Either[Validation, Long] = FieldParsers.version(raw)
