import { useQuery } from '@tanstack/react-query'
import { CheckCircle2, CircleSlash } from 'lucide-react'
import { Panel } from '../../components/Panel'
import { ErrorState, LoadingState } from '../../components/States'
import { describeError } from '../../data/apiError'
import { getImportStatus } from '../../data/imports'
import { formatDateTime, formatTool } from '../../lib/format'
import { SyncLocalSessionsButton, SyncResult } from '../imports/SyncLocalSessions'
import { IMPORT_STATUS_KEY, useLocalImport } from '../imports/useImportActions'

/** Local Claude Code and Codex session import (PRD FR-11): detected sources and manual trigger. */
export function LocalImportPanel() {
  const status = useQuery({ queryKey: IMPORT_STATUS_KEY, queryFn: getImportStatus })
  const sync = useLocalImport()

  return (
    <Panel
      title="Local session import"
      description="Reads token usage from local Claude Code and Codex logs, one project per working directory. Conversation content is never read or stored. Use it or telemetry for a given tool, not both."
      actions={<SyncLocalSessionsButton sync={sync} />}
    >
      <div className="flex flex-col gap-4">
        <SyncResult sync={sync} />
        {status.isPending ? (
          <LoadingState />
        ) : status.isError ? (
          <ErrorState problem={describeError(status.error)} onRetry={() => void status.refetch()} />
        ) : (
          <div className="grid gap-4 sm:grid-cols-2">
            <ul className="flex flex-col gap-2 text-sm">
              {status.data.sources.map((source) => (
                <li key={source.tool} className="flex items-center gap-2">
                  {source.available ? (
                    <CheckCircle2 className="size-4 text-emerald-500" />
                  ) : (
                    <CircleSlash className="size-4 text-zinc-400" />
                  )}
                  <span className="font-medium">{formatTool(source.tool)}</span>
                  <span className="text-zinc-500">{source.available ? 'sessions folder found' : 'no sessions folder'}</span>
                </li>
              ))}
            </ul>
            <p className="text-sm text-zinc-500 dark:text-zinc-400">
              {status.data.running
                ? 'An import is running.'
                : status.data.lastReport
                  ? `Last import finished ${formatDateTime(status.data.lastReport.finishedAt)}.`
                  : 'No import has run since the backend started.'}
            </p>
          </div>
        )}
      </div>
    </Panel>
  )
}
