import type { AIRequest, CreateRequestBody, RequestSource, RequestStatus, UpdateRequestBody, UsageInput } from '../../data/types'

/** Raw form values: every input is kept as typed, and converted only on submit. */
export interface RequestFormValues {
  projectId: string
  modelId: string
  status: RequestStatus
  source: RequestSource
  /** Local date and time from <input type="datetime-local">. */
  occurredAt: string
  inputTokens: string
  outputTokens: string
  cacheReadTokens: string
  cacheWriteTokens: string
  latencyMs: string
}

const COUNTERS = ['inputTokens', 'outputTokens', 'cacheReadTokens', 'cacheWriteTokens', 'latencyMs'] as const
type Counter = (typeof COUNTERS)[number]

const COUNTER_LABELS: Record<Counter, string> = {
  inputTokens: 'Input tokens',
  outputTokens: 'Output tokens',
  cacheReadTokens: 'Cache read tokens',
  cacheWriteTokens: 'Cache write tokens',
  latencyMs: 'Latency',
}

/** "2026-12-05T14:30:00Z" → "2026-12-05T15:30" in the browser's time zone. */
export function toLocalInput(iso: string): string {
  const date = new Date(iso)
  const shifted = new Date(date.getTime() - date.getTimezoneOffset() * 60_000)
  return shifted.toISOString().slice(0, 16)
}

export function emptyForm(defaults: { projectId?: string; modelId?: string } = {}): RequestFormValues {
  return {
    projectId: defaults.projectId ?? '',
    modelId: defaults.modelId ?? '',
    status: 'SUCCESS',
    source: 'MANUAL',
    occurredAt: toLocalInput(new Date().toISOString()),
    inputTokens: '',
    outputTokens: '',
    cacheReadTokens: '',
    cacheWriteTokens: '',
    latencyMs: '',
  }
}

export function formFromRequest(request: AIRequest): RequestFormValues {
  const count = (value: number | null | undefined) => (value == null ? '' : String(value))
  return {
    projectId: request.projectId,
    modelId: request.modelId,
    status: request.status,
    source: request.source,
    occurredAt: toLocalInput(request.occurredAt),
    inputTokens: count(request.usage?.inputTokens),
    outputTokens: count(request.usage?.outputTokens),
    cacheReadTokens: count(request.usage?.cacheReadTokens),
    cacheWriteTokens: count(request.usage?.cacheWriteTokens),
    latencyMs: count(request.latencyMs),
  }
}

type Parsed<T> = { ok: true; value: T } | { ok: false; message: string }

/**
 * Checks only what the browser can see (required selections, whole numbers). Every business rule,
 * such as "input and output tokens go together", is enforced and reported by the backend.
 */
function parseCommon(values: RequestFormValues): Parsed<UsageInput & { latencyMs?: number; occurredAt: string }> {
  if (!values.projectId) return { ok: false, message: 'Choose a project.' }
  if (!values.modelId) return { ok: false, message: 'Choose a model.' }
  const occurred = new Date(values.occurredAt)
  if (!values.occurredAt || Number.isNaN(occurred.getTime())) return { ok: false, message: 'Enter a valid date.' }

  const numbers: Partial<Record<Counter, number>> = {}
  for (const key of COUNTERS) {
    const raw = values[key].trim()
    if (raw === '') continue // empty means unknown, never zero
    const value = Number(raw)
    if (!Number.isSafeInteger(value) || value < 0) {
      return { ok: false, message: `${COUNTER_LABELS[key]} must be a whole number ≥ 0.` }
    }
    numbers[key] = value
  }
  return { ok: true, value: { ...numbers, occurredAt: occurred.toISOString() } }
}

export function toCreateBody(values: RequestFormValues): Parsed<CreateRequestBody> {
  const common = parseCommon(values)
  if (!common.ok) return common
  return {
    ok: true,
    value: { ...common.value, projectId: values.projectId, modelId: values.modelId, status: values.status, source: values.source },
  }
}

export function toUpdateBody(values: RequestFormValues, expectedVersion: number): Parsed<UpdateRequestBody> {
  const common = parseCommon(values)
  if (!common.ok) return common
  return {
    ok: true,
    value: { ...common.value, projectId: values.projectId, modelId: values.modelId, status: values.status, expectedVersion },
  }
}
