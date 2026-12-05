// Dashboard periods (PRD FR-06). Days are UTC calendar days, like the backend's daily series, and
// the backend period is half-open: [from, to).

export type PeriodPreset = 'today' | '7d' | '30d' | 'custom' | 'all'

export interface Period {
  preset: PeriodPreset
  /** Custom range, inclusive UTC days as "YYYY-MM-DD". Only used when preset is "custom". */
  startDay?: string
  endDay?: string
}

export const PERIOD_LABELS: Record<PeriodPreset, string> = {
  today: 'Today',
  '7d': 'Last 7 days',
  '30d': 'Last 30 days',
  custom: 'Custom range',
  all: 'All time',
}

export const PERIOD_PRESETS = Object.keys(PERIOD_LABELS) as PeriodPreset[]

export function isPeriodPreset(value: string | null): value is PeriodPreset {
  return value !== null && value in PERIOD_LABELS
}

const DAY_MS = 24 * 60 * 60 * 1000

function startOfUtcDay(date: Date): Date {
  return new Date(Date.UTC(date.getUTCFullYear(), date.getUTCMonth(), date.getUTCDate()))
}

export function toIsoDay(date: Date): string {
  return date.toISOString().slice(0, 10)
}

/**
 * Turns a period into the backend's `from`/`to` instants. "Last 7 days" includes today, so it
 * starts 6 days before today's midnight and ends at tomorrow's midnight. Returns no bound for an
 * incomplete custom range.
 */
export function periodBounds(period: Period, now: Date = new Date()): { from?: string; to?: string } {
  const tomorrow = new Date(startOfUtcDay(now).getTime() + DAY_MS)
  const daysBack = (days: number) => new Date(tomorrow.getTime() - days * DAY_MS).toISOString()

  switch (period.preset) {
    case 'all':
      return {}
    case 'today':
      return { from: daysBack(1), to: tomorrow.toISOString() }
    case '7d':
      return { from: daysBack(7), to: tomorrow.toISOString() }
    case '30d':
      return { from: daysBack(30), to: tomorrow.toISOString() }
    case 'custom': {
      if (!period.startDay || !period.endDay || period.startDay > period.endDay) return {}
      const end = new Date(Date.parse(`${period.endDay}T00:00:00Z`) + DAY_MS)
      return { from: `${period.startDay}T00:00:00Z`, to: end.toISOString() }
    }
  }
}
