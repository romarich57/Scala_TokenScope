import { Clock, Coins, Hash, Layers } from 'lucide-react'
import { StatCard } from '../../components/StatCard'
import type { Summary } from '../../data/types'
import { SERIES_COLORS } from '../../lib/colors'
import { formatCompact, formatCost, formatInteger, formatLatency, formatPercent } from '../../lib/format'

/** Section B (PRD §7.4): the four main cards, then success rate, coverage and token categories. */
export function SummarySection({ summary }: { summary: Summary }) {
  return (
    <div className="flex flex-col gap-4">
      <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
        <StatCard
          label="Total Tokens"
          icon={<Layers className="size-4" />}
          value={formatCompact(summary.totalTokens)}
          title={formatInteger(summary.totalTokens)}
          hint={`${formatCompact(summary.inputTokens)} in · ${formatCompact(summary.outputTokens)} out`}
        />
        <StatCard
          label="Estimated Cost"
          icon={<Coins className="size-4" />}
          value={formatCost(summary.knownCostUsd)}
          hint="API-price equivalent of the known costs"
        />
        <StatCard
          label="Total Requests"
          icon={<Hash className="size-4" />}
          value={formatInteger(summary.requestCount)}
          hint={`${formatInteger(summary.successfulRequests)} succeeded · ${formatInteger(summary.failedRequests)} failed`}
        />
        <StatCard
          label="Average Latency"
          icon={<Clock className="size-4" />}
          value={formatLatency(summary.averageLatencyMs)}
          hint={
            summary.averageLatencyMs == null
              ? 'No latency recorded'
              : `Over ${formatInteger(summary.requestsWithLatency)} request(s) with a known latency`
          }
        />
      </div>

      <div className="grid gap-4 lg:grid-cols-3">
        <SecondaryIndicators summary={summary} />
        <TokenBreakdown summary={summary} />
      </div>
    </div>
  )
}

function SecondaryIndicators({ summary }: { summary: Summary }) {
  const unknownUsage = summary.requestCount - summary.requestsWithUsage
  const unknownCost = summary.requestCount - summary.requestsWithCost
  const rows = [
    { label: 'Success rate', value: formatPercent(summary.successRatePercent), warn: false },
    { label: 'Requests with unknown tokens', value: formatInteger(unknownUsage), warn: unknownUsage > 0 },
    { label: 'Requests with unknown cost', value: formatInteger(unknownCost), warn: unknownCost > 0 },
  ]
  return (
    <div className="rounded-lg border border-zinc-200 bg-white p-4 dark:border-zinc-800 dark:bg-zinc-900">
      <h3 className="text-sm font-semibold">Data coverage</h3>
      <dl className="mt-3 flex flex-col gap-2 text-sm">
        {rows.map((row) => (
          <div key={row.label} className="flex justify-between gap-4">
            <dt className="text-zinc-500 dark:text-zinc-400">{row.label}</dt>
            <dd className={`font-mono tabular-nums ${row.warn ? 'font-semibold text-amber-600 dark:text-amber-400' : ''}`}>
              {row.value}
            </dd>
          </div>
        ))}
      </dl>
    </div>
  )
}

/**
 * The four token categories are always shown separately (PRD FR-06): for Claude Code, cache reads
 * are often most of the total and a single figure would be misleading.
 */
function TokenBreakdown({ summary }: { summary: Summary }) {
  const categories = [
    { label: 'Input', value: summary.inputTokens, color: SERIES_COLORS.input },
    { label: 'Output', value: summary.outputTokens, color: SERIES_COLORS.output },
    { label: 'Cache read', value: summary.cacheReadTokens, color: SERIES_COLORS.cacheRead },
    { label: 'Cache write', value: summary.cacheWriteTokens, color: SERIES_COLORS.cacheWrite },
  ]
  const total = summary.totalTokens

  return (
    <div className="rounded-lg border border-zinc-200 bg-white p-4 lg:col-span-2 dark:border-zinc-800 dark:bg-zinc-900">
      <h3 className="text-sm font-semibold">Token categories</h3>
      <div className="mt-3 flex h-2.5 overflow-hidden rounded-full bg-zinc-100 dark:bg-zinc-800">
        {total > 0 &&
          categories.map((c) => (
            <div key={c.label} style={{ width: `${(c.value / total) * 100}%`, backgroundColor: c.color }} />
          ))}
      </div>
      <dl className="mt-3 grid grid-cols-2 gap-3 sm:grid-cols-4">
        {categories.map((c) => (
          <div key={c.label}>
            <dt className="flex items-center gap-1.5 text-xs text-zinc-500 dark:text-zinc-400">
              <span className="size-2 rounded-full" style={{ backgroundColor: c.color }} />
              {c.label}
            </dt>
            <dd className="mt-0.5 font-mono text-sm font-medium tabular-nums" title={formatInteger(c.value)}>
              {formatCompact(c.value)}
              {total > 0 && (
                <span className="ml-1 text-xs font-normal text-zinc-500">{((c.value / total) * 100).toFixed(0)}%</span>
              )}
            </dd>
          </div>
        ))}
      </dl>
    </div>
  )
}
