import type { RequestSource, RequestStatus } from '../data/types'
import { formatSource } from '../lib/format'
import { providerColor } from '../lib/colors'

export function StatusBadge({ status }: { status: RequestStatus }) {
  const ok = status === 'SUCCESS'
  return (
    <span
      className={`inline-flex items-center gap-1.5 rounded-full px-2 py-0.5 text-xs font-medium ${
        ok
          ? 'bg-emerald-50 text-emerald-700 dark:bg-emerald-500/10 dark:text-emerald-400'
          : 'bg-red-50 text-red-700 dark:bg-red-500/10 dark:text-red-400'
      }`}
    >
      <span className={`size-1.5 rounded-full ${ok ? 'bg-emerald-500' : 'bg-red-500'}`} />
      {ok ? 'Success' : 'Error'}
    </span>
  )
}

/** Demo rows are always visibly labelled, so they are never mistaken for real usage (AGENTS §4.1). */
export function SourceBadge({ source }: { source: RequestSource }) {
  const demo = source === 'DEMO'
  return (
    <span
      className={`rounded px-1.5 py-0.5 text-xs ${
        demo
          ? 'bg-amber-50 font-semibold text-amber-700 ring-1 ring-amber-200 dark:bg-amber-500/10 dark:text-amber-400 dark:ring-amber-500/30'
          : 'bg-zinc-100 text-zinc-600 dark:bg-zinc-800 dark:text-zinc-400'
      }`}
    >
      {formatSource(source)}
    </span>
  )
}

export function ProviderDot({ slug, name }: { slug: string; name: string }) {
  return (
    <span className="inline-flex items-center gap-1.5">
      <span className="size-2 shrink-0 rounded-full" style={{ backgroundColor: providerColor(slug) }} />
      {name}
    </span>
  )
}
