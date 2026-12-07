/**
 * Every failure of an API call, normalised so screens can tell the PRD §7.8 states apart:
 * the backend answered with an error body (validation, conflict, ...), or it was unreachable.
 */
export class ApiError extends Error {
  readonly status: number
  readonly code: string
  readonly details: Record<string, string>

  constructor(status: number, code: string, message: string, details: Record<string, string> = {}) {
    super(message)
    this.name = 'ApiError'
    this.status = status
    this.code = code
    this.details = details
  }

  /** No usable answer: network failure, proxy without upstream, or storage down. */
  get isUnavailable(): boolean {
    return this.code === 'BACKEND_UNAVAILABLE' || this.code === 'DATABASE_UNAVAILABLE'
  }

  /** No valid session: the user must sign in again. */
  get isUnauthorized(): boolean {
    return this.status === 401
  }

  get isVersionConflict(): boolean {
    return this.code === 'VERSION_CONFLICT'
  }
}

/** What a screen shows for a failure: a short title, an explanation, and whether the API is down. */
export interface ErrorDescription {
  title: string
  detail: string
  unavailable: boolean
}

/** Turns any thrown value into a readable explanation, based on the backend error codes (PRD §12). */
export function describeError(error: unknown): ErrorDescription {
  if (!(error instanceof ApiError)) {
    const detail = error instanceof Error ? error.message : String(error)
    return { title: 'Unexpected error', detail, unavailable: false }
  }
  switch (error.code) {
    case 'BACKEND_UNAVAILABLE':
      return {
        title: 'Backend unavailable',
        detail: 'The TokenScope API does not answer. Check that the backend is running on port 8080.',
        unavailable: true,
      }
    case 'DATABASE_UNAVAILABLE':
      return { title: 'Database unavailable', detail: 'The backend cannot reach its storage.', unavailable: true }
    case 'VALIDATION_ERROR': {
      const field = error.details.field
      return { title: 'Invalid value', detail: field ? `${field}: ${error.message}` : error.message, unavailable: false }
    }
    case 'ANALYTICS_LIMIT_EXCEEDED':
      return {
        title: 'Too much data',
        detail: 'Too many consumptions match. Narrow the period or the filters.',
        unavailable: false,
      }
    case 'VERSION_CONFLICT':
      return {
        title: 'Changed elsewhere',
        detail: 'This consumption was modified since you opened it. Reload it to see the latest version.',
        unavailable: false,
      }
    case 'UNAUTHORIZED':
      return { title: 'Not signed in', detail: error.message, unavailable: false }
    case 'DUPLICATE_USERNAME':
      return { title: 'Username taken', detail: 'Choose another username.', unavailable: false }
    case 'IMPORT_ALREADY_RUNNING':
      return { title: 'Import already running', detail: 'Wait for the current import to finish.', unavailable: false }
    default:
      return { title: 'Request failed', detail: error.message, unavailable: false }
  }
}
