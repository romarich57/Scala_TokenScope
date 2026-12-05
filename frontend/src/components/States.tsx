import type { ReactNode } from 'react'
import { AlertTriangle, Inbox, Loader2, ServerOff } from 'lucide-react'
import { Button } from './Button'

// The interface states every screen must handle (PRD §7.8): loading, empty, network or validation
// error and backend unavailable. They never fall back to made-up numbers.

/** A failure as the screen should explain it (built by data/apiError.describeError). */
export interface Problem {
  title: string
  detail: string
  unavailable: boolean
}

export function LoadingState({ label = 'Loading…' }: { label?: string }) {
  return (
    <div className="flex items-center justify-center gap-2 py-12 text-sm text-zinc-500" role="status">
      <Loader2 className="size-4 animate-spin" />
      {label}
    </div>
  )
}

interface EmptyStateProps {
  title: string
  description?: string
  actions?: ReactNode
}

export function EmptyState({ title, description, actions }: EmptyStateProps) {
  return (
    <div className="flex flex-col items-center justify-center gap-3 py-12 text-center">
      <Inbox className="size-8 text-zinc-400" />
      <div>
        <p className="text-sm font-medium">{title}</p>
        {description && <p className="mt-1 max-w-md text-sm text-zinc-500 dark:text-zinc-400">{description}</p>}
      </div>
      {actions && <div className="flex flex-wrap justify-center gap-2">{actions}</div>}
    </div>
  )
}

export function ErrorState({ problem, onRetry }: { problem: Problem; onRetry?: () => void }) {
  const Icon = problem.unavailable ? ServerOff : AlertTriangle
  return (
    <div className="flex flex-col items-center justify-center gap-3 py-12 text-center" role="alert">
      <Icon className="size-8 text-red-500" />
      <div>
        <p className="text-sm font-medium">{problem.title}</p>
        <p className="mt-1 max-w-md text-sm text-zinc-500 dark:text-zinc-400">{problem.detail}</p>
      </div>
      {onRetry && <Button onClick={onRetry}>Retry</Button>}
    </div>
  )
}

/** Compact inline error, for forms and action results. */
export function InlineError({ problem, action }: { problem: Problem; action?: ReactNode }) {
  return (
    <div
      className="flex flex-wrap items-center justify-between gap-2 rounded-md bg-red-50 px-3 py-2 text-sm text-red-700 dark:bg-red-500/10 dark:text-red-400"
      role="alert"
    >
      <p>
        <span className="font-medium">{problem.title}.</span> {problem.detail}
      </p>
      {action}
    </div>
  )
}
