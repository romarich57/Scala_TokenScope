import type { ReactNode } from 'react'

interface TooltipEntry {
  name?: ReactNode
  value?: unknown
  color?: string
  dataKey?: unknown
}

interface ChartTooltipProps {
  active?: boolean
  label?: ReactNode
  payload?: readonly TooltipEntry[]
  /** Formats each value; receives the series key so cost and token series can differ. */
  format: (value: number, key: string) => string
}

/** Tooltip styled like the rest of the interface, used by every Recharts chart. */
export function ChartTooltip({ active, label, payload, format }: ChartTooltipProps) {
  if (!active || !payload?.length) return null
  return (
    <div className="rounded-md border border-zinc-200 bg-white px-3 py-2 text-xs shadow-md dark:border-zinc-700 dark:bg-zinc-900">
      {label !== undefined && <p className="mb-1 font-medium">{label}</p>}
      {payload.map((entry, index) => (
        <p key={index} className="flex items-center gap-2">
          <span className="size-2 rounded-full" style={{ backgroundColor: entry.color }} />
          <span className="text-zinc-500 dark:text-zinc-400">{entry.name}</span>
          <span className="ml-auto pl-3 font-mono tabular-nums">
            {format(Number(entry.value), String(entry.dataKey ?? ''))}
          </span>
        </p>
      ))}
    </div>
  )
}

/** Placeholder inside a chart panel when the series has nothing to draw. */
export function NoChartData({ message = 'No data for this period' }: { message?: string }) {
  return <div className="flex h-full min-h-40 items-center justify-center text-sm text-zinc-500">{message}</div>
}
