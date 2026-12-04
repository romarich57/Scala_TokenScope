package tokenscope.domain.error

import tokenscope.domain.model.{ProjectId, ProviderId, RequestId}

enum AppError:
  case Validation(field: String, message: String)
  case ProjectNotFound(id: ProjectId)
  case ProviderNotFound(ref: String)
  case ModelNotFound(ref: String)
  case RequestNotFound(id: RequestId)
  case DuplicateRequest(id: RequestId)
  case DuplicateProject(slug: String)
  case DuplicateModel(providerId: ProviderId, identifier: String)
  case VersionConflict(id: RequestId, expected: Long, actual: Long)
  case ImportAlreadyRunning
  case AnalyticsLimitExceeded(limit: Int)
  case StorageUnavailable(details: String)
