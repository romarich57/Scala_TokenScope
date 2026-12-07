package tokenscope.domain.validation

import java.time.Instant
import tokenscope.domain.error.AppError.Validation
import tokenscope.domain.model.*
import FieldParsers.{instant, nonNegative, optional, uuid}

/** Raw fields of `POST /api/v1/requests`, before validation. Strings are parsed here, in the
  * domain, so that every error names the JSON field at fault.
  */
final case class CreateRequestInput(
    projectId: String,
    status: String,
    source: String,
    occurredAt: String,
    id: Option[String] = None,
    modelId: Option[String] = None,
    provider: Option[String] = None,
    model: Option[String] = None,
    inputTokens: Option[Long] = None,
    outputTokens: Option[Long] = None,
    cacheReadTokens: Option[Long] = None,
    cacheWriteTokens: Option[Long] = None,
    latencyMs: Option[Long] = None
)

final case class UpdateRequestInput(
    projectId: String,
    status: String,
    occurredAt: String,
    expectedVersion: String,
    modelId: Option[String] = None,
    provider: Option[String] = None,
    model: Option[String] = None,
    inputTokens: Option[Long] = None,
    outputTokens: Option[Long] = None,
    cacheReadTokens: Option[Long] = None,
    cacheWriteTokens: Option[Long] = None,
    latencyMs: Option[Long] = None
)

/** A model is designated either by its UUID or by its provider slug and technical identifier. */
enum ModelRef:
  case ById(id: ModelId)
  case ByIdentifier(providerSlug: String, modelIdentifier: String)

final case class RequestData(
    projectId: ProjectId,
    model: ModelRef,
    usage: Option[TokenUsage],
    latencyMs: Option[Long],
    status: RequestStatus,
    occurredAt: Instant
)

final case class ValidCreateRequest(id: Option[RequestId], source: RequestSource, data: RequestData)
final case class ValidUpdateRequest(expectedVersion: Long, data: RequestData)

/** Pure validation of a consumption. Whether the project and model exist is checked later by
  * `RequestService`, because it requires the repositories.
  */
object RequestValidation:
  def create(raw: CreateRequestInput): Either[Validation, ValidCreateRequest] =
    for
      id <- optional(raw.id)(uuid("id", _)(RequestId.fromString))
      source <- publicSource(raw.source)
      usage <- validateUsage(
        raw.inputTokens,
        raw.outputTokens,
        raw.cacheReadTokens,
        raw.cacheWriteTokens
      )
      data <- validateData(
        raw.projectId,
        raw.modelId,
        raw.provider,
        raw.model,
        usage,
        raw.latencyMs,
        raw.status,
        raw.occurredAt
      )
    yield ValidCreateRequest(id, source, data)

  def update(raw: UpdateRequestInput): Either[Validation, ValidUpdateRequest] =
    for
      version <- FieldParsers.version(raw.expectedVersion)
      usage <- validateUsage(
        raw.inputTokens,
        raw.outputTokens,
        raw.cacheReadTokens,
        raw.cacheWriteTokens
      )
      data <- validateData(
        raw.projectId,
        raw.modelId,
        raw.provider,
        raw.model,
        usage,
        raw.latencyMs,
        raw.status,
        raw.occurredAt
      )
    yield ValidUpdateRequest(version, data)

  private def validateData(
      projectId: String,
      modelId: Option[String],
      provider: Option[String],
      model: Option[String],
      usage: Option[TokenUsage],
      latencyMs: Option[Long],
      status: String,
      occurredAt: String
  ): Either[Validation, RequestData] =
    for
      project <- uuid("projectId", projectId)(ProjectId.fromString)
      modelRef <- validateModelRef(modelId, provider, model)
      latency <- optional(latencyMs)(nonNegative("latencyMs", _))
      requestStatus <- RequestStatus
        .fromWire(status)
        .toRight[Validation](Validation("status", "Unknown request status"))
      instantValue <- instant("occurredAt", occurredAt)
    yield RequestData(project, modelRef, usage, latency, requestStatus, instantValue)

  // Imported and telemetry rows are identified by their source, so the API cannot forge one.
  private def publicSource(raw: String): Either[Validation, RequestSource] =
    RequestSource.fromWire(raw) match
      case Some(
            RequestSource.ClaudeCode | RequestSource.Codex | RequestSource.ClaudeTelemetry |
            RequestSource.CodexTelemetry
          ) =>
        Left(Validation("source", "Reserved for local imports and telemetry"))
      case Some(source) => Right(source)
      case None         => Left(Validation("source", "Unknown request source"))

  private def validateModelRef(
      modelId: Option[String],
      provider: Option[String],
      model: Option[String]
  ): Either[Validation, ModelRef] =
    (modelId, provider, model) match
      case (Some(id), None, None) =>
        uuid("modelId", id)(ModelId.fromString).map(ModelRef.ById.apply)
      case (None, Some(slug), Some(identifier)) =>
        for
          validSlug <- ProjectValidation.validateSlug("provider", slug)
          validId <- ModelValidation.validateIdentifier("model", identifier)
        yield ModelRef.ByIdentifier(validSlug, validId)
      case (None, Some(_), None) => Left(Validation("model", "Required when provider is supplied"))
      case (None, None, Some(_)) => Left(Validation("provider", "Required when model is supplied"))
      case _ => Left(Validation("modelId", "Provide either modelId or provider and model"))

  // Usage is all or nothing (PRD FR-04): input and output tokens together, or no usage at all
  // (unknown, not zero). Once base usage is known, an absent cache counter means no cache use.
  private def validateUsage(
      input: Option[Long],
      output: Option[Long],
      read: Option[Long],
      write: Option[Long]
  ): Either[Validation, Option[TokenUsage]] =
    (input, output) match
      case (Some(in), Some(out)) =>
        for
          validIn <- nonNegative("inputTokens", in)
          validOut <- nonNegative("outputTokens", out)
          validRead <- nonNegative("cacheReadTokens", read.getOrElse(0L))
          validWrite <- nonNegative("cacheWriteTokens", write.getOrElse(0L))
          // Reports and sorting use a Long per request. Reject overflow before storing raw counters.
          _ <- checkedSum(validIn, validOut, "outputTokens")
            .flatMap(checkedSum(_, validRead, "cacheReadTokens"))
            .flatMap(checkedSum(_, validWrite, "cacheWriteTokens"))
        yield Some(TokenUsage(validIn, validOut, validRead, validWrite))
      case (Some(_), None) =>
        Left(Validation("outputTokens", "Required when input tokens are supplied"))
      case (None, Some(_)) =>
        Left(Validation("inputTokens", "Required when output tokens are supplied"))
      case (None, None) =>
        if read.isDefined then
          Left(Validation("cacheReadTokens", "Requires known input and output tokens"))
        else if write.isDefined then
          Left(Validation("cacheWriteTokens", "Requires known input and output tokens"))
        else Right(None)

  private def checkedSum(left: Long, right: Long, field: String): Either[Validation, Long] =
    if left <= Long.MaxValue - right then Right(left + right)
    else Left(Validation(field, "Total tokens exceed the maximum supported count"))
