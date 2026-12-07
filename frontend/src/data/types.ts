// TypeScript mirror of the backend API contract (backend/src/main/scala/tokenscope/api/dto).
// The backend is the source of truth: when this file and /openapi.json disagree, the backend wins.
//
// Wire conventions kept as-is:
// - amounts (costs, prices) are decimal strings, never JSON numbers, so no precision is lost;
// - an unknown value is `null`, never 0 (usage, cost, latency, pricing).

export type RequestStatus = 'SUCCESS' | 'ERROR'
export const REQUEST_STATUSES: readonly RequestStatus[] = ['SUCCESS', 'ERROR']

export type RequestSource =
  | 'MANUAL'
  | 'EXTERNAL'
  | 'DEMO'
  | 'PLAYGROUND'
  | 'CLAUDE_CODE'
  | 'CODEX'
  | 'CLAUDE_TELEMETRY'
  | 'CODEX_TELEMETRY'
export const REQUEST_SOURCES: readonly RequestSource[] = [
  'MANUAL',
  'EXTERNAL',
  'DEMO',
  'PLAYGROUND',
  'CLAUDE_CODE',
  'CODEX',
  'CLAUDE_TELEMETRY',
  'CODEX_TELEMETRY',
]
/** Sources the API accepts on creation: the import and telemetry sources are reserved to those channels. */
export const WRITABLE_SOURCES: readonly RequestSource[] = ['MANUAL', 'EXTERNAL', 'PLAYGROUND']

export type SortField = 'occurredAt' | 'cost' | 'totalTokens' | 'latency'
export type SortOrder = 'asc' | 'desc'
export type RankingMetric = 'totalTokens' | 'totalCost' | 'requestCount' | 'averageLatency'

/** Error body shared by every failed response (PRD §12). */
export interface ErrorBody {
  error: { code: string; message: string; details: Record<string, string> }
}

// ---- Catalogue -------------------------------------------------------------------------------

export interface Project {
  id: string
  name: string
  slug: string
  description: string | null
  localPath: string | null
  createdAt: string
}

export interface Provider {
  id: string
  slug: string
  name: string
  createdAt: string
}

/** Prices in US dollars per million tokens. */
export interface Pricing {
  inputPricePerMillion: string
  outputPricePerMillion: string
  cacheReadPricePerMillion: string | null
  cacheWritePricePerMillion: string | null
}

export interface Model {
  id: string
  providerId: string
  providerSlug: string
  name: string
  modelIdentifier: string
  pricing: Pricing | null
  createdAt: string
  updatedAt: string
}

// ---- Consumptions ----------------------------------------------------------------------------

export interface Usage {
  inputTokens: number
  outputTokens: number
  cacheReadTokens: number
  cacheWriteTokens: number
  totalTokens: number
}

export interface AIRequest {
  id: string
  projectId: string
  projectName: string
  modelId: string
  modelIdentifier: string
  modelName: string
  providerId: string
  providerSlug: string
  providerName: string
  usage: Usage | null
  /** Price snapshot copied when the consumption was recorded. */
  pricing: Pricing | null
  costUsd: string | null
  latencyMs: number | null
  status: RequestStatus
  source: RequestSource
  occurredAt: string
  createdAt: string
  updatedAt: string
  /** Optimistic-locking version, sent back on update and delete. */
  version: number
}

export interface Pagination {
  page: number
  limit: number
  total: number
  totalPages: number
}

export interface RequestsPage {
  data: AIRequest[]
  pagination: Pagination
}

/** Token counters shared by creation and update. Input and output go together, or neither. */
export interface UsageInput {
  inputTokens?: number
  outputTokens?: number
  cacheReadTokens?: number
  cacheWriteTokens?: number
}

export interface CreateRequestBody extends UsageInput {
  projectId: string
  modelId: string
  status: RequestStatus
  source: RequestSource
  occurredAt: string
  latencyMs?: number
}

export interface UpdateRequestBody extends UsageInput {
  projectId: string
  modelId: string
  status: RequestStatus
  occurredAt: string
  latencyMs?: number
  expectedVersion: number
}

// ---- Filters and paging ----------------------------------------------------------------------

/** Filters shared by the history, the statistics and the CSV export. `to` is exclusive. */
export interface RequestFilters {
  projectId?: string
  providerId?: string
  modelId?: string
  status?: RequestStatus
  source?: RequestSource
  from?: string
  to?: string
}

export interface PageQuery {
  page: number
  limit: number
  sort: SortField
  order: SortOrder
}

// ---- Statistics ------------------------------------------------------------------------------

export interface Summary {
  requestCount: number
  requestsWithUsage: number
  requestsWithCost: number
  requestsWithLatency: number
  inputTokens: number
  outputTokens: number
  cacheReadTokens: number
  cacheWriteTokens: number
  totalTokens: number
  knownCostUsd: string
  averageLatencyMs: number | null
  successfulRequests: number
  failedRequests: number
  successRatePercent: number | null
}

export interface DailyPoint {
  date: string
  requestCount: number
  inputTokens: number
  outputTokens: number
  cacheReadTokens: number
  cacheWriteTokens: number
  totalTokens: number
  knownCostUsd: string
}

interface GroupStats {
  id: string
  name: string
  requestCount: number
  totalTokens: number
  knownCostUsd: string
  averageLatencyMs: number | null
}

export interface ProviderStats extends GroupStats {
  slug: string
}

export interface ModelStats extends GroupStats {
  identifier: string
  providerSlug: string
}

export type ProjectBreakdown = GroupStats

export interface StatsReport {
  summary: Summary
  daily: DailyPoint[]
  byProvider: ProviderStats[]
  byModel: ModelStats[]
  byProject: ProjectBreakdown[]
}

export interface RankingEntry {
  rank: number
  modelId: string
  modelIdentifier: string
  modelName: string
  providerSlug: string
  /** Decimal string; a cost when the metric is totalCost. */
  value: string
  requestCount: number
}

export interface TopResponse {
  metric: RankingMetric
  n: number
  entries: RankingEntry[]
}

export interface ProjectStats {
  id: string
  name: string
  slug: string
  description: string | null
  createdAt: string
  requestCount: number
  totalTokens: number
  knownCostUsd: string
  lastRequestAt: string | null
}

// ---- Demo and local import -------------------------------------------------------------------

export interface DemoReport {
  projectsCreated: number
  modelsCreated: number
  requestsInserted: number
  requestsSkipped: number
}

export interface ImportSourceReport {
  tool: string
  available: boolean
  filesScanned: number
  filesSkippedUnchanged: number
  imported: number
  duplicates: number
  invalidLines: number
}

export interface ImportReport {
  startedAt: string
  finishedAt: string
  sources: ImportSourceReport[]
  projectsCreated: number
  modelsCreated: number
}

export interface ImportStatus {
  running: boolean
  lastReport: ImportReport | null
  sources: { tool: string; available: boolean }[]
}

// ---- Account ---------------------------------------------------------------------------------

/** The signed-in user. The telemetry token identifies the account when tools send telemetry. */
export interface User {
  id: string
  username: string
  telemetryToken: string
}

export interface Credentials {
  username: string
  password: string
}
