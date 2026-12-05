import { Bar, BarChart, CartesianGrid, Legend, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts'
import { ChartTooltip, NoChartData } from '../../components/charts/ChartTooltip'
import { AXIS_PROPS, GRID_COLOR } from '../../components/charts/chartStyles'
import { Panel } from '../../components/Panel'
import type { DailyPoint } from '../../data/types'
import { SERIES_COLORS } from '../../lib/colors'
import { costToNumber, formatCompact, formatCost, formatDay, formatInteger } from '../../lib/format'

const CHART_HEIGHT = 260

/** Section C (PRD §7.4): daily input/output tokens and daily estimated cost, by UTC day. */
export function DailyCharts({ daily }: { daily: DailyPoint[] }) {
  const points = daily.map((day) => ({
    day: formatDay(day.date),
    input: day.inputTokens,
    output: day.outputTokens,
    cost: costToNumber(day.knownCostUsd),
  }))
  const hasTokens = points.some((p) => p.input > 0 || p.output > 0)
  const hasCost = points.some((p) => p.cost > 0)

  return (
    <div className="grid gap-4 lg:grid-cols-2">
      <Panel title="Daily tokens" description="Input and output tokens per UTC day">
        <div style={{ height: CHART_HEIGHT }}>
          {hasTokens ? (
            <ResponsiveContainer>
              <BarChart data={points} margin={{ top: 4, right: 4, bottom: 0, left: 0 }}>
                <CartesianGrid vertical={false} stroke={GRID_COLOR} />
                <XAxis dataKey="day" {...AXIS_PROPS} minTickGap={16} />
                <YAxis {...AXIS_PROPS} width={48} tickFormatter={(v: number) => formatCompact(v)} />
                <Tooltip
                  cursor={{ fill: GRID_COLOR }}
                  content={(props) => <ChartTooltip {...props} format={(v) => formatInteger(v)} />}
                />
                <Legend iconType="circle" iconSize={8} wrapperStyle={{ fontSize: 12 }} />
                <Bar dataKey="input" name="Input" stackId="tokens" fill={SERIES_COLORS.input} />
                <Bar dataKey="output" name="Output" stackId="tokens" fill={SERIES_COLORS.output} radius={[3, 3, 0, 0]} />
              </BarChart>
            </ResponsiveContainer>
          ) : (
            <NoChartData />
          )}
        </div>
      </Panel>

      <Panel title="Daily estimated cost" description="Sum of the known costs per UTC day, in USD">
        <div style={{ height: CHART_HEIGHT }}>
          {hasCost ? (
            <ResponsiveContainer>
              <BarChart data={points} margin={{ top: 4, right: 4, bottom: 0, left: 0 }}>
                <CartesianGrid vertical={false} stroke={GRID_COLOR} />
                <XAxis dataKey="day" {...AXIS_PROPS} minTickGap={16} />
                <YAxis {...AXIS_PROPS} width={56} tickFormatter={(v: number) => `$${formatCompact(v)}`} />
                <Tooltip
                  cursor={{ fill: GRID_COLOR }}
                  content={(props) => <ChartTooltip {...props} format={(v) => formatCost(String(v))} />}
                />
                <Bar dataKey="cost" name="Cost" fill={SERIES_COLORS.cost} radius={[3, 3, 0, 0]} />
              </BarChart>
            </ResponsiveContainer>
          ) : (
            <NoChartData message="No known cost for this period" />
          )}
        </div>
      </Panel>
    </div>
  )
}
