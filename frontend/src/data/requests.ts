import { getFile, getJson, sendDelete, sendJson, toQueryString, type DownloadedFile } from './httpClient'
import type {
  AIRequest,
  CreateRequestBody,
  PageQuery,
  RequestFilters,
  RequestsPage,
  UpdateRequestBody,
} from './types'

/** GET /requests: one page of consumptions matching the filters. */
export function listRequests(filters: RequestFilters, page: PageQuery): Promise<RequestsPage> {
  return getJson(`/requests${toQueryString({ ...filters, ...page })}`)
}

export function getRequest(id: string): Promise<AIRequest> {
  return getJson(`/requests/${encodeURIComponent(id)}`)
}

/** POST /requests: the backend prices the consumption with the model's current tariff. */
export function createRequest(body: CreateRequestBody): Promise<AIRequest> {
  return sendJson('POST', '/requests', body)
}

/** PUT /requests/{id}: fails with VERSION_CONFLICT if someone changed it since `expectedVersion`. */
export function updateRequest(id: string, body: UpdateRequestBody): Promise<AIRequest> {
  return sendJson('PUT', `/requests/${encodeURIComponent(id)}`, body)
}

export function deleteRequest(id: string, expectedVersion: number): Promise<void> {
  return sendDelete(`/requests/${encodeURIComponent(id)}${toQueryString({ expectedVersion })}`)
}

/** GET /requests/export/csv: every matching consumption, not only the current page. */
export function exportRequestsCsv(filters: RequestFilters): Promise<DownloadedFile> {
  return getFile(`/requests/export/csv${toQueryString({ ...filters })}`, 'tokenscope-requests.csv')
}
