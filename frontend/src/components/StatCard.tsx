import type { ReactNode } from 'react'

interface StatCardProps {
  label: string
  value: string
  /** Secondary line under the value, e.g. a breakdown or a caveat. */
  hint?: ReactNode
  icon?: ReactNode
  /** Full value shown on hover when `value` is abbreviated. */
  title?: string
}

export function StatCard({ label, value, hint, icon, title }: StatCardProps) {
  return (
    <div className="rounded-lg border border-zinc-200 bg-white p-4 dark:border-zinc-800 dark:bg-zinc-900">
      <div className="flex items-center justify-between text-sm text-zinc-500 dark:text-zinc-400">
        <span>{label}</span>
        {icon && <span className="text-zinc-400 dark:text-zinc-500">{icon}</span>}
      </div>
      <p className="mt-2 font-mono text-2xl font-semibold tracking-tight tabular-nums" title={title}>
        {value}
      </p>
      {hint && <div className="mt-1 text-xs text-zinc-500 dark:text-zinc-400">{hint}</div>}
    </div>
  )
}
