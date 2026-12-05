import { Bar, BarChart, Cell, Pie, PieChart, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts'
import { ChartTooltip, NoChartData } from '../../components/charts/ChartTooltip'
import { AXIS_PROPS, GRID_COLOR } from '../../components/charts/chartStyles'
import { Panel } from '../../components/Panel'
import type { ModelStats, ProjectBreakdown, ProviderStats } from '../../data/types'
import { categoryColor, providerColor } from '../../lib/colors'
import { costToNumber, formatCompact, formatCost, formatInteger, formatLatency } from '../../lib/format'

/** Bars shown at most in a horizontal chart; the backend already orders groups by cost. */
const MAX_BARS = 8

/** Tokens by provider (PRD FR-06 chart 3), one fixed colour per provider. */
export function ProvidersChart({ providers }: { providers: ProviderStats[] }) {
  const slices = providers.filter((p) => p.totalTokens > 0)
  return (
    <Panel title="Tokens by provider">
      <div className="h-64">
        {slices.length === 0 ? (
          <NoChartData />
        ) : (
          <div className="flex h-full items-center gap-4">
            <ResponsiveContainer width="55%">
              <PieChart>
                <Pie data={slices} dataKey="totalTokens" nameKey="name" innerRadius="58%" outerRadius="90%" strokeWidth={0}>
                  {slices.map((p) => (
                    <Cell key={p.id} fill={providerColor(p.slug)} />
                  ))}
                </Pie>
                <Tooltip content={(props) => <ChartTooltip {...props} format={(v) => formatInteger(v)} />} />
              </PieChart>
            </ResponsiveContainer>
            <ul className="flex flex-1 flex-col gap-2 text-sm">
              {slices.map((p) => (
                <li key={p.id} className="flex items-center gap-2">
                  <span className="size-2 shrink-0 rounded-full" style={{ backgroundColor: providerColor(p.slug) }} />
                  <span className="truncate">{p.name}</span>
                  <span className="ml-auto font-mono text-xs tabular-nums text-zinc-500">{formatCompact(p.totalTokens)}</span>
                </li>
              ))}
            </ul>
          </div>
        )}
      </div>
    </Panel>
  )
}

interface HorizontalBarsProps {
  rows: { key: string; label: string; value: number; color: string }[]
  format: (value: number) => string
  emptyMessage?: string
}

function HorizontalBars({ rows, format, emptyMessage }: HorizontalBarsProps) {
  if (rows.length === 0) return <NoChartData message={emptyMessage} />
  return (
    <ResponsiveContainer>
      <BarChart data={rows} layout="vertical" margin={{ top: 0, right: 16, bottom: 0, left: 0 }}>
        <XAxis type="number" {...AXIS_PROPS} tickFormatter={(v: number) => format(v)} />
        <YAxis type="category" dataKey="label" {...AXIS_PROPS} width={130} interval={0} />
        <Tooltip
          cursor={{ fill: GRID_COLOR }}
          content={(props) => <ChartTooltip {...props} format={(v) => format(v)} />}
        />
        <Bar dataKey="value" name="Value" radius={[0, 3, 3, 0]} barSize={14}>
          {rows.map((row) => (
            <Cell key={row.key} fill={row.color} />
          ))}
        </Bar>
      </BarChart>
    </ResponsiveContainer>
  )
}

/** Estimated cost by model (PRD FR-06 chart 4), coloured by provider. */
export function ModelCostChart({ models }: { models: ModelStats[] }) {
  const rows = models
    .filter((m) => costToNumber(m.knownCostUsd) > 0)
    .slice(0, MAX_BARS)
    .map((m) => ({ key: m.id, label: m.name, value: costToNumber(m.knownCostUsd), color: providerColor(m.providerSlug) }))
  return (
    <Panel title="Cost by model" description="Known costs, most expensive first">
      <div className="h-64">
        <HorizontalBars rows={rows} format={(v) => formatCost(String(v))} emptyMessage="No known cost for this period" />
      </div>
    </Panel>
  )
}

/** Projects ranked by estimated cost, as ordered by the backend (PRD FR-06 chart 5). */
export function ProjectsChart({ projects }: { projects: ProjectBreakdown[] }) {
  const rows = projects
    .filter((p) => p.requestCount > 0)
    .slice(0, MAX_BARS)
    .map((p, index) => ({
      key: p.id,
      label: p.name,
      value: costToNumber(p.knownCostUsd),
      color: categoryColor(index),
    }))
  return (
    <Panel title="Top projects" description="By estimated cost">
      <div className="h-64">
        <HorizontalBars rows={rows} format={(v) => formatCost(String(v))} />
      </div>
    </Panel>
  )
}

/** Average latency by model (PRD FR-06 chart 6). Models without a known latency are left out. */
export function LatencyChart({ models }: { models: ModelStats[] }) {
  const rows = models
    .filter((m) => m.averageLatencyMs != null)
    .slice(0, MAX_BARS)
    .map((m) => ({ key: m.id, label: m.name, value: m.averageLatencyMs ?? 0, color: providerColor(m.providerSlug) }))
  return (
    <Panel title="Average latency by model">
      <div className="h-64">
        <HorizontalBars rows={rows} format={formatLatency} emptyMessage="No latency recorded for this period" />
      </div>
    </Panel>
  )
}
