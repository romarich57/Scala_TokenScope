import { ApiError } from './apiError'
import type { ErrorBody } from './types'

/** Base path of the REST API. The dev server and the production container proxy it to the backend. */
const API_PREFIX = '/api/v1'

/** Statuses a reverse proxy returns when the backend process cannot be reached. */
const PROXY_UNREACHABLE = new Set([502, 503, 504])

type QueryValue = string | number | undefined

/** Builds a query string, leaving out unset values so the backend applies its own defaults. */
export function toQueryString(params: Record<string, QueryValue>): string {
  const query = new URLSearchParams()
  for (const [key, value] of Object.entries(params)) {
    if (value !== undefined && value !== '') query.set(key, String(value))
  }
  const text = query.toString()
  return text ? `?${text}` : ''
}

async function send(path: string, init: RequestInit = {}): Promise<Response> {
  let response: Response
  try {
    response = await fetch(`${API_PREFIX}${path}`, {
      ...init,
      headers: { Accept: 'application/json', ...init.headers },
    })
  } catch {
    throw new ApiError(0, 'BACKEND_UNAVAILABLE', 'The backend cannot be reached')
  }
  if (!response.ok) throw await toApiError(response)
  return response
}

async function toApiError(response: Response): Promise<ApiError> {
  const body = await response.json().catch(() => null)
  if (isErrorBody(body)) {
    const { code, message, details } = body.error
    return new ApiError(response.status, code, message, details)
  }
  // A body that is not the backend's error format comes from the proxy in front of it.
  if (PROXY_UNREACHABLE.has(response.status)) {
    return new ApiError(response.status, 'BACKEND_UNAVAILABLE', 'The backend cannot be reached')
  }
  return new ApiError(response.status, 'HTTP_ERROR', `Unexpected HTTP ${response.status} response`)
}

function isErrorBody(value: unknown): value is ErrorBody {
  if (typeof value !== 'object' || value === null || !('error' in value)) return false
  const error = (value as { error: unknown }).error
  return typeof error === 'object' && error !== null && 'code' in error && 'message' in error
}

export async function getJson<T>(path: string): Promise<T> {
  const response = await send(path)
  return (await response.json()) as T
}

export async function sendJson<T>(method: 'POST' | 'PUT' | 'PATCH', path: string, body?: unknown, headers: Record<string, string> = {}): Promise<T> {
  const response = await send(path, {
    method,
    headers: { ...(body === undefined ? {} : { 'Content-Type': 'application/json' }), ...headers },
    body: body === undefined ? undefined : JSON.stringify(body),
  })
  return (await response.json()) as T
}

export async function sendDelete(path: string): Promise<void> {
  await send(path, { method: 'DELETE' })
}

/** A request whose success has no body (204 No Content). */
export async function sendWithoutResult(method: 'POST', path: string): Promise<void> {
  await send(path, { method })
}

/** A downloaded file with the name chosen by the backend (Content-Disposition). */
export interface DownloadedFile {
  blob: Blob
  filename: string
}

export async function getFile(path: string, fallbackName: string): Promise<DownloadedFile> {
  const response = await send(path, { headers: { Accept: 'text/csv' } })
  const disposition = response.headers.get('Content-Disposition') ?? ''
  const filename = /filename="([^"]+)"/.exec(disposition)?.[1] ?? fallbackName
  return { blob: await response.blob(), filename }
}
