import { useState } from 'react'
import { useQuery } from '@tanstack/react-query'
import { Link } from 'react-router'
import { ChevronRight, Plus } from 'lucide-react'
import { Button } from '../../components/Button'
import { PageHeader } from '../../components/PageHeader'
import { Panel } from '../../components/Panel'
import { EmptyState, ErrorState, LoadingState } from '../../components/States'
import { describeError } from '../../data/apiError'
import { getProjectStats } from '../../data/stats'
import { formatCompact, formatCost, formatDateTime, formatInteger } from '../../lib/format'
import { usageKeys } from '../queryKeys'
import { CreateProjectModal } from './CreateProjectModal'

/** Projects with their totals over all time (PRD §7.6). */
export function ProjectsPage() {
  const [creating, setCreating] = useState(false)
  const projects = useQuery({ queryKey: usageKeys.projectStats({}), queryFn: () => getProjectStats({}) })

  return (
    <>
      <PageHeader
        title="Projects"
        description="Totals over all time. Open a project to see its dashboard."
        actions={
          <Button variant="primary" onClick={() => setCreating(true)} icon={<Plus className="size-4" />}>
            Create Project
          </Button>
        }
      />

      <Panel>
        {projects.isPending ? (
          <LoadingState label="Loading projects…" />
        ) : projects.isError ? (
          <ErrorState problem={describeError(projects.error)} onRetry={() => void projects.refetch()} />
        ) : projects.data.length === 0 ? (
          <EmptyState
            title="No project yet"
            description="Create a project to start recording consumptions."
            actions={<Button onClick={() => setCreating(true)}>Create Project</Button>}
          />
        ) : (
          <ul className="-mx-4 -my-4 divide-y divide-zinc-100 dark:divide-zinc-800">
            {projects.data.map((project) => (
              <li key={project.id}>
                <Link
                  to={`/?projectId=${encodeURIComponent(project.id)}&period=all`}
                  className="flex items-center gap-6 px-4 py-3 hover:bg-zinc-50 dark:hover:bg-zinc-800/40"
                >
                  <div className="min-w-0 flex-1">
                    <p className="font-medium">{project.name}</p>
                    <p className="truncate text-sm text-zinc-500 dark:text-zinc-400">
                      {project.description ?? <span className="font-mono text-xs">{project.slug}</span>}
                    </p>
                  </div>
                  <Metric label="Requests" value={formatInteger(project.requestCount)} />
                  <Metric label="Tokens" value={formatCompact(project.totalTokens)} title={formatInteger(project.totalTokens)} />
                  <Metric label="Est. cost" value={formatCost(project.knownCostUsd)} />
                  <Metric label="Created" value={formatDateTime(project.createdAt)} plain />
                  <ChevronRight className="size-4 shrink-0 text-zinc-400" />
                </Link>
              </li>
            ))}
          </ul>
        )}
      </Panel>

      {creating && <CreateProjectModal onClose={() => setCreating(false)} />}
    </>
  )
}

function Metric({ label, value, title, plain = false }: { label: string; value: string; title?: string; plain?: boolean }) {
  return (
    <div className="hidden w-28 text-right sm:block">
      <p className="text-xs text-zinc-500 dark:text-zinc-400">{label}</p>
      <p className={`text-sm ${plain ? '' : 'font-mono tabular-nums'}`} title={title}>
        {value}
      </p>
    </div>
  )
}
