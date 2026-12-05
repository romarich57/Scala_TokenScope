import type { ReactNode } from 'react'
import { ArrowDown, ArrowUp, ArrowUpDown, Eye, Pencil, Trash2 } from 'lucide-react'
import { ProviderDot, SourceBadge, StatusBadge } from '../../components/Badges'
import type { AIRequest, SortField, SortOrder } from '../../data/types'
import { formatCompact, formatCost, formatDateTime, formatInteger, formatLatency } from '../../lib/format'

interface Column {
  label: string
  /** Set when the backend can sort on this column. */
  sort?: SortField
  align?: 'right'
}

// Columns of PRD §7.5, in order. Sorting is done by the backend, on the fields it supports.
const COLUMNS: Column[] = [
  { label: 'Date', sort: 'occurredAt' },
  { label: 'Project' },
  { label: 'Provider' },
  { label: 'Model' },
  { label: 'Input', align: 'right' },
  { label: 'Output', align: 'right' },
  { label: 'Total tokens', sort: 'totalTokens', align: 'right' },
  { label: 'Cost', sort: 'cost', align: 'right' },
  { label: 'Latency', sort: 'latency', align: 'right' },
  { label: 'Status' },
  { label: 'Actions', align: 'right' },
]

interface RequestsTableProps {
  rows: AIRequest[]
  sort: SortField
  order: SortOrder
  onSort: (sort: SortField, order: SortOrder) => void
  onView: (row: AIRequest) => void
  onEdit: (row: AIRequest) => void
  onDelete: (row: AIRequest) => void
}

export function RequestsTable({ rows, sort, order, onSort, onView, onEdit, onDelete }: RequestsTableProps) {
  return (
    <div className="overflow-x-auto">
      <table className="w-full text-sm">
        <thead className="text-xs text-zinc-500 dark:text-zinc-400">
          <tr className="border-b border-zinc-200 dark:border-zinc-800">
            {COLUMNS.map((column) => (
              <th
                key={column.label}
                className={`px-3 py-2 font-medium whitespace-nowrap ${column.align === 'right' ? 'text-right' : 'text-left'}`}
                aria-sort={column.sort === sort ? (order === 'asc' ? 'ascending' : 'descending') : undefined}
              >
                {column.sort ? (
                  <SortButton column={column} field={column.sort} active={column.sort === sort} order={order} onSort={onSort} />
                ) : (
                  column.label
                )}
              </th>
            ))}
          </tr>
        </thead>
        <tbody className="divide-y divide-zinc-100 dark:divide-zinc-800">
          {rows.map((row) => (
            <tr key={row.id} className="hover:bg-zinc-50 dark:hover:bg-zinc-800/40">
              <td className="px-3 py-2 whitespace-nowrap text-zinc-500" title={row.occurredAt}>
                {formatDateTime(row.occurredAt)}
              </td>
              <td className="px-3 py-2">
                <span className="flex items-center gap-2">
                  {row.projectName}
                  {row.source !== 'MANUAL' && <SourceBadge source={row.source} />}
                </span>
              </td>
              <td className="px-3 py-2 whitespace-nowrap">
                <ProviderDot slug={row.providerSlug} name={row.providerName} />
              </td>
              <td className="px-3 py-2" title={row.modelIdentifier}>
                {row.modelName}
              </td>
              <NumberCell value={row.usage?.inputTokens} />
              <NumberCell value={row.usage?.outputTokens} />
              <NumberCell value={row.usage?.totalTokens} />
              <td className="px-3 py-2 text-right font-mono tabular-nums">{formatCost(row.costUsd)}</td>
              <td className="px-3 py-2 text-right font-mono tabular-nums">{formatLatency(row.latencyMs)}</td>
              <td className="px-3 py-2">
                <StatusBadge status={row.status} />
              </td>
              <td className="px-3 py-2">
                <div className="flex justify-end gap-1">
                  <IconButton label="View details" onClick={() => onView(row)} icon={<Eye className="size-4" />} />
                  <IconButton label="Edit" onClick={() => onEdit(row)} icon={<Pencil className="size-4" />} />
                  <IconButton label="Delete" danger onClick={() => onDelete(row)} icon={<Trash2 className="size-4" />} />
                </div>
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  )
}

function NumberCell({ value }: { value: number | undefined }) {
  return (
    <td className="px-3 py-2 text-right font-mono tabular-nums" title={formatInteger(value)}>
      {formatCompact(value)}
    </td>
  )
}

interface SortButtonProps {
  column: Column
  field: SortField
  active: boolean
  order: SortOrder
  onSort: (sort: SortField, order: SortOrder) => void
}

/** First click sorts descending (largest or most recent first), the next one flips the order. */
function SortButton({ column, field, active, order, onSort }: SortButtonProps) {
  const Icon = !active ? ArrowUpDown : order === 'asc' ? ArrowUp : ArrowDown
  return (
    <button
      type="button"
      onClick={() => onSort(field, active && order === 'desc' ? 'asc' : 'desc')}
      className={`inline-flex items-center gap-1 hover:text-zinc-900 dark:hover:text-zinc-100 ${
        active ? 'text-zinc-900 dark:text-zinc-100' : ''
      }`}
    >
      {column.label}
      <Icon className="size-3" />
    </button>
  )
}

function IconButton({ label, icon, onClick, danger = false }: { label: string; icon: ReactNode; onClick: () => void; danger?: boolean }) {
  return (
    <button
      type="button"
      title={label}
      aria-label={label}
      onClick={onClick}
      className={`rounded p-1.5 text-zinc-500 hover:bg-zinc-100 dark:hover:bg-zinc-800 ${
        danger ? 'hover:text-red-600 dark:hover:text-red-400' : 'hover:text-zinc-900 dark:hover:text-zinc-100'
      }`}
    >
      {icon}
    </button>
  )
}
