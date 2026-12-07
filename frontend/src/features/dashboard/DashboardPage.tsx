import { useQuery } from '@tanstack/react-query'
import { Link } from 'react-router'
import { Download, RotateCw, TriangleAlert } from 'lucide-react'
import { Button } from '../../components/Button'
import { buttonClass } from '../../components/buttonStyles'
import { PageHeader } from '../../components/PageHeader'
import { EmptyState, ErrorState, InlineError, LoadingState } from '../../components/States'
import { describeError } from '../../data/apiError'
import { getStats } from '../../data/stats'
import type { Summary } from '../../data/types'
import { formatInteger } from '../../lib/format'
import { FilterBar } from '../filters/FilterBar'
import { useUrlFilters } from '../filters/useUrlFilters'
import { DemoLoadButton } from '../imports/DemoLoadButton'
import { SyncLocalSessionsButton, SyncResult } from '../imports/SyncLocalSessions'
import { useLocalImport } from '../imports/useImportActions'
import { usageKeys } from '../queryKeys'
import { useCsvExport } from '../requests/useCsvExport'
import { LatencyChart, ModelCostChart, ProjectsChart, ProvidersChart } from './BreakdownCharts'
import { DailyCharts } from './DailyCharts'
import { RecentRequests } from './RecentRequests'
import { SummarySection } from './SummarySection'
import { LiveIndicator } from './LiveIndicator'
import { TopModels } from './TopModels'

/** Main screen (PRD §7.4, FR-06): every indicator and chart follows the same filters. */
export function DashboardPage() {
  const { selection, filters, update } = useUrlFilters('7d')
  const stats = useQuery({ queryKey: usageKeys.stats(filters), queryFn: () => getStats(filters) })
  const exportCsv = useCsvExport()
  const sync = useLocalImport()

  return (
    <>
      <PageHeader
        title="Dashboard"
        description="AI token usage and estimated cost, computed by the TokenScope backend."
        actions={
          <>
            <Button
              onClick={() => void stats.refetch()}
              disabled={stats.isFetching}
              icon={<RotateCw className={`size-4 ${stats.isFetching ? 'animate-spin' : ''}`} />}
            >
              Refresh
            </Button>
            <Button
              onClick={() => exportCsv.mutate(filters)}
              disabled={exportCsv.isPending}
              icon={<Download className="size-4" />}
            >
              Export CSV
            </Button>
            <SyncLocalSessionsButton sync={sync} />
          </>
        }
      />

      <div className="mb-6 flex flex-col gap-3">
        <LiveIndicator />
        <FilterBar selection={selection} onChange={update} />
        <SyncResult sync={sync} />
        {exportCsv.isError && <InlineError problem={describeError(exportCsv.error)} />}
      </div>

      {stats.isPending ? (
        <LoadingState label="Loading statistics…" />
      ) : stats.isError ? (
        <ErrorState problem={describeError(stats.error)} onRetry={() => void stats.refetch()} />
      ) : stats.data.summary.requestCount === 0 ? (
        <NoUsage onShowAllTime={() => update({ period: 'all' })} />
      ) : (
        <div className="flex flex-col gap-6">
          <PartialDataNotice summary={stats.data.summary} />
          <SummarySection summary={stats.data.summary} />
          <DailyCharts daily={stats.data.daily} />
          <div className="grid gap-4 lg:grid-cols-2">
            <ProvidersChart providers={stats.data.byProvider} />
            <TopModels filters={filters} />
            <ModelCostChart models={stats.data.byModel} />
            <ProjectsChart projects={stats.data.byProject} />
            <LatencyChart models={stats.data.byModel} />
          </div>
          <RecentRequests filters={filters} />
        </div>
      )}
    </>
  )
}

/** Shown when tokens or costs are unknown for some requests: the totals then cover only part of them. */
function PartialDataNotice({ summary }: { summary: Summary }) {
  const unknownUsage = summary.requestCount - summary.requestsWithUsage
  const unknownCost = summary.requestCount - summary.requestsWithCost
  if (unknownUsage === 0 && unknownCost === 0) return null
  return (
    <p className="flex items-start gap-2 rounded-md border border-amber-200 bg-amber-50 px-3 py-2 text-sm text-amber-800 dark:border-amber-500/30 dark:bg-amber-500/10 dark:text-amber-300">
      <TriangleAlert className="mt-0.5 size-4 shrink-0" />
      <span>
        Partial data: {formatInteger(unknownUsage)} request(s) have unknown tokens and {formatInteger(unknownCost)} have
        an unknown cost (missing pricing). They are counted as requests but left out of the token and cost totals.
      </span>
    </p>
  )
}

/** Empty state (PRD §7.8): invite to record a first request or load the demo dataset. */
function NoUsage({ onShowAllTime }: { onShowAllTime: () => void }) {
  return (
    <EmptyState
      title="No consumption for these filters"
      description="Record a first request, import your local Claude Code and Codex sessions, or load the demo dataset. Demo data is always labelled as such."
      actions={
        <>
          <DemoLoadButton />
          <Link to="/requests?new=1" className={buttonClass()}>
            Record a request
          </Link>
          <Button variant="ghost" onClick={onShowAllTime}>
            Show all time
          </Button>
        </>
      }
    />
  )
}
