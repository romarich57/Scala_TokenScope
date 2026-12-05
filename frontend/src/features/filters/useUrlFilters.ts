import { useMemo } from 'react'
import { useSearchParams } from 'react-router'
import { REQUEST_SOURCES, REQUEST_STATUSES, type RequestFilters, type RequestSource, type RequestStatus } from '../../data/types'
import { isPeriodPreset, periodBounds, type Period, type PeriodPreset } from '../../lib/period'

/** Filters chosen in the interface, before the period is turned into instants. */
export interface FilterSelection {
  period: Period
  projectId?: string
  providerId?: string
  modelId?: string
  status?: RequestStatus
  source?: RequestSource
}

type SelectionKey = Exclude<keyof FilterSelection, 'period'>
const ID_KEYS = ['projectId', 'providerId', 'modelId'] as const

function oneOf<T extends string>(allowed: readonly T[], raw: string | null): T | undefined {
  return allowed.find((value) => value === raw)
}

/**
 * Filters live in the URL, so they survive a reload, a mutation or a link from another page
 * (PRD §7.9: active filters are kept). Unknown values in the URL are ignored rather than sent.
 */
export function useUrlFilters(defaultPreset: PeriodPreset) {
  const [params, setParams] = useSearchParams()

  const selection = useMemo<FilterSelection>(() => {
    const preset = params.get('period')
    const ids = Object.fromEntries(ID_KEYS.map((key) => [key, params.get(key) ?? undefined]))
    return {
      period: {
        preset: isPeriodPreset(preset) ? preset : defaultPreset,
        startDay: params.get('start') ?? undefined,
        endDay: params.get('end') ?? undefined,
      },
      ...ids,
      status: oneOf(REQUEST_STATUSES, params.get('status')),
      source: oneOf(REQUEST_SOURCES, params.get('source')),
    }
  }, [params, defaultPreset])

  // Computed once per selection: the bounds only move at UTC midnight, so query keys stay stable.
  const filters = useMemo<RequestFilters>(() => {
    const { period, ...rest } = selection
    return { ...rest, ...periodBounds(period) }
  }, [selection])

  /** Updates some filters; an empty value removes the filter. Any page parameter is reset. */
  function update(changes: Partial<Record<SelectionKey | 'period' | 'start' | 'end', string>>) {
    setParams(
      (current) => {
        const next = new URLSearchParams(current)
        for (const [key, value] of Object.entries(changes)) {
          if (value) next.set(key, value)
          else next.delete(key)
        }
        // A provider change can make the selected model inconsistent.
        if ('providerId' in changes) next.delete('modelId')
        next.delete('page')
        return next
      },
      { replace: true },
    )
  }

  return { selection, filters, update, params, setParams }
}
