import { RefreshCcw, X } from 'lucide-react'
import { Button } from '../../components/Button'
import { InlineError } from '../../components/States'
import { describeError } from '../../data/apiError'
import type { ImportReport } from '../../data/types'
import { formatInteger, formatSource } from '../../lib/format'
import { useLocalImport } from './useImportActions'

/** "Sync local sessions" button of the dashboard header (PRD §7.4 A, FR-11). */
export function SyncLocalSessionsButton({ sync }: { sync: ReturnType<typeof useLocalImport> }) {
  return (
    <Button
      onClick={() => sync.mutate()}
      disabled={sync.isPending}
      icon={<RefreshCcw className={`size-4 ${sync.isPending ? 'animate-spin' : ''}`} />}
    >
      {sync.isPending ? 'Syncing…' : 'Sync local sessions'}
    </Button>
  )
}

/** Summary shown under the header once an import has finished or failed. */
export function SyncResult({ sync }: { sync: ReturnType<typeof useLocalImport> }) {
  if (sync.isError) {
    return <InlineError problem={describeError(sync.error)} action={<DismissButton onClick={sync.reset} />} />
  }
  if (sync.isSuccess) return <ImportSummary report={sync.data} onDismiss={sync.reset} />
  return null
}

function ImportSummary({ report, onDismiss }: { report: ImportReport; onDismiss: () => void }) {
  return (
    <div className="rounded-md border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm dark:border-emerald-500/30 dark:bg-emerald-500/10">
      <div className="flex items-start justify-between gap-4">
        <p className="font-medium text-emerald-800 dark:text-emerald-300">
          Local import finished: {formatInteger(report.projectsCreated)} project(s) and{' '}
          {formatInteger(report.modelsCreated)} model(s) created.
        </p>
        <DismissButton onClick={onDismiss} />
      </div>
      <ul className="mt-2 grid gap-1 text-emerald-900 sm:grid-cols-2 dark:text-emerald-200">
        {report.sources.map((source) => (
          <li key={source.tool}>
            <span className="font-medium">{formatSource(source.tool)}</span>
            {source.available
              ? `: ${formatInteger(source.imported)} imported, ${formatInteger(source.duplicates)} already known, ` +
                `${formatInteger(source.filesScanned)} file(s) scanned, ${formatInteger(source.invalidLines)} invalid line(s)`
              : ': no sessions folder found'}
          </li>
        ))}
      </ul>
    </div>
  )
}

function DismissButton({ onClick }: { onClick: () => void }) {
  return (
    <button type="button" onClick={onClick} aria-label="Dismiss" className="rounded p-0.5 opacity-70 hover:opacity-100">
      <X className="size-4" />
    </button>
  )
}
