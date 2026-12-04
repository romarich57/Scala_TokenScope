package tokenscope.api.dto

import tokenscope.domain.model.{Page, PageRequest, RequestView}
import tokenscope.domain.validation.{CreateRequestInput, UpdateRequestInput}
import zio.schema.{Schema, derived}
import zio.schema.annotation.optionalField

final case class CreateRequestBody(
    projectId: String,
    status: String,
    source: String,
    occurredAt: String,
    @optionalField id: Option[String] = None,
    @optionalField modelId: Option[String] = None,
    @optionalField provider: Option[String] = None,
    @optionalField model: Option[String] = None,
    @optionalField inputTokens: Option[Long] = None,
    @optionalField outputTokens: Option[Long] = None,
    @optionalField cacheReadTokens: Option[Long] = None,
    @optionalField cacheWriteTokens: Option[Long] = None,
    @optionalField latencyMs: Option[Long] = None
) derives Schema:
  def toInput: CreateRequestInput =
    CreateRequestInput(
      projectId,
      status,
      source,
      occurredAt,
      id,
      modelId,
      provider,
      model,
      inputTokens,
      outputTokens,
      cacheReadTokens,
      cacheWriteTokens,
      latencyMs
    )

final case class UpdateRequestBody(
    projectId: String,
    status: String,
    occurredAt: String,
    expectedVersion: Long,
    @optionalField modelId: Option[String] = None,
    @optionalField provider: Option[String] = None,
    @optionalField model: Option[String] = None,
    @optionalField inputTokens: Option[Long] = None,
    @optionalField outputTokens: Option[Long] = None,
    @optionalField cacheReadTokens: Option[Long] = None,
    @optionalField cacheWriteTokens: Option[Long] = None,
    @optionalField latencyMs: Option[Long] = None
) derives Schema:
  def toInput: UpdateRequestInput =
    UpdateRequestInput(
      projectId,
      status,
      occurredAt,
      expectedVersion.toString,
      modelId,
      provider,
      model,
      inputTokens,
      outputTokens,
      cacheReadTokens,
      cacheWriteTokens,
      latencyMs
    )

final case class RequestResponse(
    id: String,
    projectId: String,
    projectName: String,
    modelId: String,
    modelIdentifier: String,
    modelName: String,
    providerId: String,
    providerSlug: String,
    providerName: String,
    inputTokens: Option[Long],
    outputTokens: Option[Long],
    cacheReadTokens: Option[Long],
    cacheWriteTokens: Option[Long],
    totalTokens: Option[Long],
    inputPricePerMillion: Option[String],
    outputPricePerMillion: Option[String],
    cacheReadPricePerMillion: Option[String],
    cacheWritePricePerMillion: Option[String],
    costUsd: Option[String],
    latencyMs: Option[Long],
    status: String,
    source: String,
    occurredAt: String,
    createdAt: String,
    updatedAt: String,
    version: Long
)

object RequestResponse:
  given Schema[RequestResponse] = RequestResponseSchema.value

  def from(view: RequestView): RequestResponse =
    val row = view.request
    val usage = row.usage
    val price = row.pricing
    RequestResponse(
      row.id.value.toString,
      row.projectId.value.toString,
      view.projectName,
      row.modelId.value.toString,
      view.modelIdentifier,
      view.modelName,
      view.providerId.value.toString,
      view.providerSlug,
      view.providerName,
      usage.map(_.inputTokens),
      usage.map(_.outputTokens),
      usage.map(_.cacheReadTokens),
      usage.map(_.cacheWriteTokens),
      usage.map(_.total),
      price.map(value => WireNumbers.plain(value.inputPricePerMillion)),
      price.map(value => WireNumbers.plain(value.outputPricePerMillion)),
      price.flatMap(_.cacheReadPricePerMillion).map(WireNumbers.plain),
      price.flatMap(_.cacheWritePricePerMillion).map(WireNumbers.plain),
      row.costUsd.map(WireNumbers.cost),
      row.latencyMs,
      row.status.wire,
      row.source.wire,
      row.occurredAt.toString,
      row.createdAt.toString,
      row.updatedAt.toString,
      row.version
    )

final case class Pagination(page: Int, limit: Int, total: Long, totalPages: Long) derives Schema
final case class RequestsResponse(data: List[RequestResponse], pagination: Pagination)
    derives Schema

object RequestsResponse:
  def from(result: Page[RequestView], page: PageRequest): RequestsResponse =
    RequestsResponse(
      result.items.map(RequestResponse.from),
      Pagination(page.page, page.limit, result.total, result.totalPages(page.limit))
    )
