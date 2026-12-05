import { useState } from 'react'
import { useQuery } from '@tanstack/react-query'
import { Select } from '../../components/Field'
import { Panel } from '../../components/Panel'
import { ErrorState, LoadingState } from '../../components/States'
import { describeError } from '../../data/apiError'
import { getTopModels } from '../../data/stats'
import type { RankingMetric, RequestFilters } from '../../data/types'
import { providerColor } from '../../lib/colors'
import { formatCompact, formatCost, formatInteger, formatLatency } from '../../lib/format'
import { usageKeys } from '../queryKeys'

const TOP_SIZE = 5

const METRICS: { value: RankingMetric; label: string; format: (value: string) => string }[] = [
  { value: 'totalTokens', label: 'Tokens', format: (v) => formatCompact(Number(v)) },
  { value: 'totalCost', label: 'Cost', format: formatCost },
  { value: 'requestCount', label: 'Requests', format: (v) => formatInteger(Number(v)) },
  { value: 'averageLatency', label: 'Latency', format: (v) => formatLatency(Number(v)) },
]

/** Model ranking (PRD FR-07), computed by GET /stats/top with the dashboard filters. */
export function TopModels({ filters }: { filters: RequestFilters }) {
  const [metric, setMetric] = useState<RankingMetric>('totalTokens')
  const top = useQuery({
    queryKey: usageKeys.top(filters, metric, TOP_SIZE),
    queryFn: () => getTopModels(filters, metric, TOP_SIZE),
  })
  const format = METRICS.find((m) => m.value === metric)?.format ?? String

  return (
    <Panel
      title={`Top ${TOP_SIZE} models`}
      actions={
        <Select
          aria-label="Ranking metric"
          className="w-auto py-1 text-xs"
          value={metric}
          options={METRICS}
          onValueChange={(value) => setMetric(value as RankingMetric)}
        />
      }
    >
      <div className="h-64">
        {top.isPending ? (
          <LoadingState />
        ) : top.isError ? (
          <ErrorState problem={describeError(top.error)} onRetry={() => void top.refetch()} />
        ) : top.data.entries.length === 0 ? (
          <p className="py-12 text-center text-sm text-zinc-500">No model matches these filters</p>
        ) : (
          <ol className="flex flex-col divide-y divide-zinc-100 dark:divide-zinc-800">
            {top.data.entries.map((entry) => (
              <li key={entry.modelId} className="flex items-center gap-3 py-2.5 text-sm">
                <span className="w-5 font-mono text-xs text-zinc-400">#{entry.rank}</span>
                <span className="size-2 shrink-0 rounded-full" style={{ backgroundColor: providerColor(entry.providerSlug) }} />
                <span className="min-w-0 flex-1">
                  <span className="block truncate font-medium">{entry.modelName}</span>
                  <span className="block truncate font-mono text-xs text-zinc-500">{entry.modelIdentifier}</span>
                </span>
                <span className="text-right">
                  <span className="block font-mono tabular-nums">{format(entry.value)}</span>
                  <span className="block text-xs text-zinc-500">{formatInteger(entry.requestCount)} req.</span>
                </span>
              </li>
            ))}
          </ol>
        )}
      </div>
    </Panel>
  )
}
