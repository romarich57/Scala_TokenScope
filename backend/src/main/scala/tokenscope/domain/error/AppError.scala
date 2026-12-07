package tokenscope.domain.error

import tokenscope.domain.model.{ProjectId, ProviderId, RequestId}

/** Every expected failure, as values in the ZIO error channel. Each case maps to one HTTP status in
  * `api/ApiErrors`; unexpected exceptions are defects and become a generic 500 instead.
  */
enum AppError:
  case Validation(field: String, message: String)
  case Unauthorized(message: String)
  case DuplicateUsername(username: String)
  case ProjectNotFound(id: ProjectId)
  case ProviderNotFound(ref: String)
  case ModelNotFound(ref: String)
  case RequestNotFound(id: RequestId)
  case DuplicateRequest(id: RequestId)
  case DuplicateProject(slug: String)
  case DuplicateModel(providerId: ProviderId, identifier: String)
  // Optimistic locking failure: the client must re-read the row and retry with its new version.
  case VersionConflict(id: RequestId, expected: Long, actual: Long)
  case ImportAlreadyRunning
  case AnalyticsLimitExceeded(limit: Int)
  // `details` is for logs only; the HTTP response never includes it.
  case StorageUnavailable(details: String)
