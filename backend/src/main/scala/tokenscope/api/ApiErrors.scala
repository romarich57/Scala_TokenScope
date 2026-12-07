package tokenscope.api

import tokenscope.domain.error.AppError
import zio.{Cause, Chunk, ZIO, ZNothing}
import zio.http.*
import zio.http.codec.*
import zio.http.endpoint.{AuthType, Endpoint}
import zio.schema.{Schema, derived}

/** Body shared by every error response (PRD §12): a stable code for clients, a readable message and
  * string details such as the invalid field.
  */
final case class ErrorDetail(code: String, message: String, details: Map[String, String])
    derives Schema
final case class ErrorResponse(error: ErrorDetail) derives Schema
private[api] final case class ApiFailure(status: Status, body: ErrorResponse)

/** Maps application errors and codec failures to HTTP statuses and the shared error body. Internal
  * causes (database messages, stack traces) are logged at most, never sent to the client.
  */
private[api] object ApiErrors:
  private val invalid = Status.BadRequest
  private val notFound = Status.NotFound
  private val conflict = Status.Conflict
  private val unavailable = Status.ServiceUnavailable
  private val internal = Status.InternalServerError
  private val unauthorized = Status.Unauthorized
  private val errorContent =
    ContentCodec.content[ErrorResponse](using HttpContentCodec.json.only[ErrorResponse])

  def endpoint[P, I, O, A <: AuthType](
      endpoint: Endpoint[P, I, ZNothing, O, A],
      statuses: Status*
  ): Endpoint[P, I, ApiFailure, O, A] =
    // Each fixed status stays visible to OpenAPI. The encoder chooses the matching branch.
    val codecs = (List(internal, unavailable) ++ statuses).distinct.map(failureCodec).reduce(_ | _)
    endpoint.copy(error = codecs, codecError = codecFailure(invalid) | codecFailure(internal))

  /** Turns the typed errors of a service call into HTTP failures. */
  def map[R, A](effect: ZIO[R, AppError, A]): ZIO[R, ApiFailure, A] = effect.mapError(from)

  // A defect becomes a generic 500 and its cause is only logged. An interruption (client gone,
  // shutdown) is propagated instead of being reported as a failure.
  def unexpected(cause: Cause[Nothing]): ZIO[Any, Nothing, Response] =
    if cause.isInterruptedOnly then ZIO.interrupt
    else ZIO.logErrorCause("HTTP request failed unexpectedly", cause).as(respond(internalFailure))

  def oversized: Response =
    respond(
      failure(
        Status.RequestEntityTooLarge,
        "REQUEST_TOO_LARGE",
        "Request body must not exceed 1 MiB"
      )
    )

  def response(error: AppError): Response = respond(from(error))

  def unauthorized: Response = respond(failure(Status.Unauthorized, "UNAUTHORIZED", "Bearer credential required"))

  def malformedBody: Response = respond(from(AppError.Validation("body", "Invalid request body")))

  def unauthorizedResponse(message: String = "Authentication required"): Response =
    respond(failure(unauthorized, "UNAUTHORIZED", message))

  private def from(error: AppError): ApiFailure = error match
    case AppError.Validation(field, message) =>
      failure(invalid, "VALIDATION_ERROR", message, "field" -> field)
    case AppError.ProjectNotFound(id) =>
      failure(notFound, "PROJECT_NOT_FOUND", "Project not found", "id" -> id.value.toString)
    case AppError.ProviderNotFound(ref) =>
      failure(notFound, "PROVIDER_NOT_FOUND", "Provider not found", "ref" -> ref)
    case AppError.ModelNotFound(ref) =>
      failure(notFound, "MODEL_NOT_FOUND", "Model not found", "ref" -> ref)
    case AppError.RequestNotFound(id) =>
      failure(notFound, "REQUEST_NOT_FOUND", "Request not found", "id" -> id.value.toString)
    case AppError.DuplicateRequest(id) =>
      failure(conflict, "DUPLICATE_REQUEST", "Request already exists", "id" -> id.value.toString)
    case AppError.DuplicateProject(slug) =>
      failure(conflict, "DUPLICATE_PROJECT", "Project already exists", "slug" -> slug)
    case AppError.DuplicateModel(providerId, identifier) =>
      failure(
        conflict,
        "DUPLICATE_MODEL",
        "Model already exists",
        "providerId" -> providerId.value.toString,
        "modelIdentifier" -> identifier
      )
    case AppError.VersionConflict(id, expected, actual) =>
      failure(
        conflict,
        "VERSION_CONFLICT",
        "Request version has changed",
        "id" -> id.value.toString,
        "expected" -> expected.toString,
        "actual" -> actual.toString
      )
    case AppError.ImportAlreadyRunning =>
      failure(conflict, "IMPORT_ALREADY_RUNNING", "Import already running", "running" -> "true")
    case AppError.AnalyticsLimitExceeded(limit) =>
      failure(
        Status.UnprocessableEntity,
        "ANALYTICS_LIMIT_EXCEEDED",
        "Too many matching requests; narrow the filters",
        "limit" -> limit.toString
      )
    // The database message is dropped so connection details never reach the client.
    case AppError.StorageUnavailable(_) =>
      failure(unavailable, "DATABASE_UNAVAILABLE", "Storage is unavailable")

    case AppError.Unauthorized(message) =>
      failure(unauthorized, "UNAUTHORIZED", message)
    case AppError.DuplicateUsername(username) =>
      failure(conflict, "DUPLICATE_USERNAME", "Username already taken", "username" -> username)

  private val internalFailure = failure(internal, "INTERNAL_ERROR", "An unexpected error occurred")

  private def failure(
      status: Status,
      code: String,
      message: String,
      details: (String, String)*
  ): ApiFailure =
    ApiFailure(status, ErrorResponse(ErrorDetail(code, message, details.toMap)))

  private def respond(error: ApiFailure): Response =
    failureCodec(error.status).encodeResponse(error, Chunk.empty, CodecConfig.defaultConfig)

  private def failureCodec(status: Status): HttpCodec[HttpCodecType.ResponseType, ApiFailure] =
    (errorContent ++ StatusCodec.status(status)).transformOrFailRight(body =>
      ApiFailure(status, body)
    )(error => Either.cond(error.status == status, error.body, "Different error status"))

  // Query and body decoding errors raised by ZIO HTTP reuse the validation error body, so clients
  // handle one format whatever layer rejected the input.
  private def codecFailure(status: Status): HttpCodec[HttpCodecType.ResponseType, HttpCodecError] =
    (errorContent ++ StatusCodec.status(status)).transformOrFailRight[HttpCodecError](body =>
      HttpCodecError.CustomError(body.error.code, body.error.message)
    ) { error =>
      val response = error match
        case HttpCodecError.EncodingResponseError    => internalFailure
        case HttpCodecError.MissingQueryParam(field) => from(AppError.Validation(field, "Required"))
        case HttpCodecError.MissingQueryParams(fields) if fields.size == 1 =>
          from(AppError.Validation(fields.headOption.getOrElse("query"), "Required"))
        case HttpCodecError.InvalidQueryParamCount(field, _, _) =>
          from(AppError.Validation(field, "Expected exactly one value"))
        case HttpCodecError.MalformedQueryParam(field, _) =>
          from(AppError.Validation(field, "Invalid query parameter"))
        case _: HttpCodecError.QueryParamError =>
          from(AppError.Validation("query", "Invalid query parameters"))
        case _ => from(AppError.Validation("body", "Invalid request body"))
      Either.cond(response.status == status, response.body, "Different codec error status")
    }
