// Display formatting only (PRD §7.9): these functions never compute a cost or a statistic, they
// turn the values returned by the backend into text. An unknown value is shown as an em dash.

export const UNKNOWN = '—'

const compactNumber = new Intl.NumberFormat('en-US', { notation: 'compact', maximumFractionDigits: 1 })
const fullNumber = new Intl.NumberFormat('en-US')

/** 1234567 → "1.2M". */
export function formatCompact(value: number | null | undefined): string {
  return value == null ? UNKNOWN : compactNumber.format(value)
}

/** 1234567 → "1,234,567". */
export function formatInteger(value: number | null | undefined): string {
  return value == null ? UNKNOWN : fullNumber.format(value)
}

/**
 * Backend amounts are decimal strings with 12 decimals. Small amounts keep more digits so a
 * cheap request does not read as $0.00.
 */
export function formatCost(value: string | null | undefined): string {
  if (value == null) return UNKNOWN
  const amount = Number(value)
  if (!Number.isFinite(amount)) return UNKNOWN
  if (amount === 0) return '$0.00'
  const digits = Math.abs(amount) >= 1 ? 2 : Math.abs(amount) >= 0.01 ? 4 : 6
  return `$${amount.toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: digits })}`
}

/** Converts a decimal string to a number for chart scales only. */
export function costToNumber(value: string): number {
  const amount = Number(value)
  return Number.isFinite(amount) ? amount : 0
}

/** Price per million tokens: "3", "0.075" → "$3.00", "$0.075". */
export function formatPrice(value: string | null | undefined): string {
  if (value == null) return UNKNOWN
  const amount = Number(value)
  return Number.isFinite(amount)
    ? `$${amount.toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 8 })}`
    : UNKNOWN
}

export function formatLatency(ms: number | null | undefined): string {
  if (ms == null) return UNKNOWN
  return ms >= 1000 ? `${(ms / 1000).toFixed(2)} s` : `${Math.round(ms)} ms`
}

export function formatPercent(value: number | null | undefined): string {
  return value == null ? UNKNOWN : `${value.toFixed(1)} %`
}

const dateTime = new Intl.DateTimeFormat('en-GB', { dateStyle: 'medium', timeStyle: 'short' })
const shortDay = new Intl.DateTimeFormat('en-GB', { day: '2-digit', month: 'short', timeZone: 'UTC' })

/** Instants are stored in UTC and shown in the browser's time zone. */
export function formatDateTime(iso: string | null | undefined): string {
  return iso == null ? UNKNOWN : dateTime.format(new Date(iso))
}

/** A UTC calendar day of the daily series ("2026-12-05") → "05 Dec". */
export function formatDay(isoDate: string): string {
  return shortDay.format(new Date(`${isoDate}T00:00:00Z`))
}

const SOURCE_LABELS: Record<string, string> = {
  MANUAL: 'Manual',
  EXTERNAL: 'External',
  DEMO: 'Demo',
  PLAYGROUND: 'Playground',
  // The same tool reaches TokenScope by two channels; the label tells them apart.
  CLAUDE_CODE: 'Claude Code (local import)',
  CODEX: 'Codex (local import)',
  CLAUDE_TELEMETRY: 'Claude Code (telemetry)',
  CODEX_TELEMETRY: 'Codex (telemetry)',
}

const TOOL_LABELS: Record<string, string> = { CLAUDE_CODE: 'Claude Code', CODEX: 'Codex' }

/** Name of an importable tool, as reported by the local import (no channel in the label). */
export function formatTool(tool: string): string {
  return TOOL_LABELS[tool] ?? tool
}

export function formatSource(source: string): string {
  return SOURCE_LABELS[source] ?? source
}
