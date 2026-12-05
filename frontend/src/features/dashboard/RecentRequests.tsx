import { useQuery } from '@tanstack/react-query'
import { Link } from 'react-router'
import { ProviderDot, SourceBadge, StatusBadge } from '../../components/Badges'
import { Panel } from '../../components/Panel'
import { ErrorState, LoadingState } from '../../components/States'
import { describeError } from '../../data/apiError'
import { listRequests } from '../../data/requests'
import type { PageQuery, RequestFilters } from '../../data/types'
import { formatCompact, formatCost, formatDateTime, formatInteger, formatLatency } from '../../lib/format'
import { usageKeys } from '../queryKeys'

const RECENT: PageQuery = { page: 1, limit: 10, sort: 'occurredAt', order: 'desc' }

/** Section E (PRD §7.4): the ten most recent consumptions matching the dashboard filters. */
export function RecentRequests({ filters }: { filters: RequestFilters }) {
  const recent = useQuery({
    queryKey: usageKeys.requests(filters, RECENT),
    queryFn: () => listRequests(filters, RECENT),
  })

  return (
    <Panel
      title="Recent activity"
      actions={
        <Link to="/requests" className="text-sm font-medium text-indigo-600 hover:underline dark:text-indigo-400">
          View all
        </Link>
      }
    >
      {recent.isPending ? (
        <LoadingState />
      ) : recent.isError ? (
        <ErrorState problem={describeError(recent.error)} onRetry={() => void recent.refetch()} />
      ) : recent.data.data.length === 0 ? (
        <p className="py-8 text-center text-sm text-zinc-500">No consumption for these filters</p>
      ) : (
        <div className="-mx-4 -my-4 overflow-x-auto">
          <table className="w-full text-sm">
            <thead className="text-left text-xs text-zinc-500 dark:text-zinc-400">
              <tr className="border-b border-zinc-100 dark:border-zinc-800">
                {['Date', 'Project', 'Provider', 'Model', 'Tokens', 'Cost', 'Latency', 'Status'].map((h) => (
                  <th key={h} className="px-4 py-2 font-medium">
                    {h}
                  </th>
                ))}
              </tr>
            </thead>
            <tbody className="divide-y divide-zinc-100 dark:divide-zinc-800">
              {recent.data.data.map((r) => (
                <tr key={r.id}>
                  <td className="px-4 py-2 whitespace-nowrap text-zinc-500" title={r.occurredAt}>
                    {formatDateTime(r.occurredAt)}
                  </td>
                  <td className="px-4 py-2">
                    <span className="flex items-center gap-2">
                      {r.projectName}
                      {r.source === 'DEMO' && <SourceBadge source={r.source} />}
                    </span>
                  </td>
                  <td className="px-4 py-2">
                    <ProviderDot slug={r.providerSlug} name={r.providerName} />
                  </td>
                  <td className="px-4 py-2">{r.modelName}</td>
                  <td className="px-4 py-2 font-mono tabular-nums" title={formatInteger(r.usage?.totalTokens)}>
                    {formatCompact(r.usage?.totalTokens)}
                  </td>
                  <td className="px-4 py-2 font-mono tabular-nums">{formatCost(r.costUsd)}</td>
                  <td className="px-4 py-2 font-mono tabular-nums">{formatLatency(r.latencyMs)}</td>
                  <td className="px-4 py-2">
                    <StatusBadge status={r.status} />
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </Panel>
  )
}
