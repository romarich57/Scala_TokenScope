import { Select, TextInput } from '../../components/Field'
import { REQUEST_SOURCES, REQUEST_STATUSES } from '../../data/types'
import { formatSource } from '../../lib/format'
import { PERIOD_LABELS, PERIOD_PRESETS } from '../../lib/period'
import type { FilterSelection } from './useUrlFilters'
import { useCatalog } from './useCatalog'

/** Each control is as wide as its content, capped so that all the filters fit on one line. */
const COMPACT = 'w-auto max-w-44'

interface FilterBarProps {
  selection: FilterSelection
  onChange: (changes: Record<string, string>) => void
}

/** Period, project, provider, model, status and source filters (PRD FR-06). */
export function FilterBar({ selection, onChange }: FilterBarProps) {
  const { projects, providers, models } = useCatalog()
  const visibleModels = selection.providerId ? models.filter((m) => m.providerId === selection.providerId) : models
  const { period } = selection

  return (
    <div className="flex flex-wrap items-center gap-2">
      <Select
        aria-label="Period"
        className={COMPACT}
        value={period.preset}
        options={PERIOD_PRESETS.map((preset) => ({ value: preset, label: PERIOD_LABELS[preset] }))}
        onValueChange={(value) => onChange({ period: value })}
      />
      {period.preset === 'custom' && (
        <>
          <TextInput
            type="date"
            aria-label="First day (UTC)"
            className={COMPACT}
            value={period.startDay ?? ''}
            onChange={(event) => onChange({ start: event.target.value })}
          />
          <span className="text-sm text-zinc-500">to</span>
          <TextInput
            type="date"
            aria-label="Last day (UTC)"
            className={COMPACT}
            value={period.endDay ?? ''}
            min={period.startDay}
            onChange={(event) => onChange({ end: event.target.value })}
          />
        </>
      )}
      <Select
        aria-label="Project"
        className={COMPACT}
        value={selection.projectId ?? ''}
        placeholder="All projects"
        options={projects.map((p) => ({ value: p.id, label: p.name }))}
        onValueChange={(value) => onChange({ projectId: value })}
      />
      <Select
        aria-label="Provider"
        className={COMPACT}
        value={selection.providerId ?? ''}
        placeholder="All providers"
        options={providers.map((p) => ({ value: p.id, label: p.name }))}
        onValueChange={(value) => onChange({ providerId: value })}
      />
      <Select
        aria-label="Model"
        className={COMPACT}
        value={selection.modelId ?? ''}
        placeholder="All models"
        options={visibleModels.map((m) => ({ value: m.id, label: m.name }))}
        onValueChange={(value) => onChange({ modelId: value })}
      />
      <Select
        aria-label="Status"
        className={COMPACT}
        value={selection.status ?? ''}
        placeholder="All statuses"
        options={REQUEST_STATUSES.map((s) => ({ value: s, label: s === 'SUCCESS' ? 'Success' : 'Error' }))}
        onValueChange={(value) => onChange({ status: value })}
      />
      <Select
        aria-label="Source"
        className={COMPACT}
        value={selection.source ?? ''}
        placeholder="All sources"
        options={REQUEST_SOURCES.map((s) => ({ value: s, label: formatSource(s) }))}
        onValueChange={(value) => onChange({ source: value })}
      />
    </div>
  )
}
