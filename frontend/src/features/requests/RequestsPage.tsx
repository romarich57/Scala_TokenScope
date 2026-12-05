import { useState } from 'react'
import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { Download, Plus } from 'lucide-react'
import { Button } from '../../components/Button'
import { Pagination } from '../../components/Pagination'
import { PageHeader } from '../../components/PageHeader'
import { Panel } from '../../components/Panel'
import { EmptyState, ErrorState, InlineError, LoadingState } from '../../components/States'
import { describeError } from '../../data/apiError'
import { listRequests } from '../../data/requests'
import type { AIRequest, PageQuery, SortField, SortOrder } from '../../data/types'
import { FilterBar } from '../filters/FilterBar'
import { useUrlFilters } from '../filters/useUrlFilters'
import { DemoLoadButton } from '../imports/DemoLoadButton'
import { usageKeys } from '../queryKeys'
import { DeleteRequestModal } from './DeleteRequestModal'
import { RequestDetailsModal } from './RequestDetailsModal'
import { RequestFormModal } from './RequestFormModal'
import { RequestsTable } from './RequestsTable'
import { useCsvExport } from './useCsvExport'

const SORT_FIELDS: readonly SortField[] = ['occurredAt', 'cost', 'totalTokens', 'latency']
const DEFAULT_LIMIT = 20

/** Which dialog is open; only one at a time. */
type Dialog =
  | { kind: 'create' }
  | { kind: 'view'; row: AIRequest }
  | { kind: 'edit'; row: AIRequest }
  | { kind: 'delete'; row: AIRequest }

/** Consumption history (PRD §7.5): filter, sort, page, export, and create, view, edit or delete. */
export function RequestsPage() {
  const { selection, filters, update, params, setParams } = useUrlFilters('all')
  const page = readPage(params)
  const exportCsv = useCsvExport()
  // "?new=1" comes from the dashboard's "Record a request" invitation.
  const [dialog, setDialog] = useState<Dialog | null>(() => (params.get('new') ? { kind: 'create' } : null))

  const requests = useQuery({
    queryKey: usageKeys.requests(filters, page),
    queryFn: () => listRequests(filters, page),
    placeholderData: keepPreviousData,
  })

  function setPageParams(changes: Partial<Record<keyof PageQuery, string | number>>) {
    setParams(
      (current) => {
        const next = new URLSearchParams(current)
        for (const [key, value] of Object.entries(changes)) next.set(key, String(value))
        return next
      },
      { replace: true },
    )
  }

  function closeDialog() {
    setDialog(null)
    if (!params.has('new')) return
    setParams(
      (current) => {
        const next = new URLSearchParams(current)
        next.delete('new')
        return next
      },
      { replace: true },
    )
  }

  return (
    <>
      <PageHeader
        title="Requests"
        description="Every recorded consumption, with its tokens, cost and latency."
        actions={
          <>
            <Button onClick={() => exportCsv.mutate(filters)} disabled={exportCsv.isPending} icon={<Download className="size-4" />}>
              Export CSV
            </Button>
            <Button variant="primary" onClick={() => setDialog({ kind: 'create' })} icon={<Plus className="size-4" />}>
              Add consumption
            </Button>
          </>
        }
      />

      <div className="mb-4 flex flex-col gap-3">
        <FilterBar selection={selection} onChange={update} />
        {exportCsv.isError && <InlineError problem={describeError(exportCsv.error)} />}
      </div>

      <Panel>
        {requests.isPending ? (
          <LoadingState label="Loading requests…" />
        ) : requests.isError ? (
          <ErrorState problem={describeError(requests.error)} onRetry={() => void requests.refetch()} />
        ) : requests.data.data.length === 0 && page.page > 1 ? (
          // Happens after deleting the last row of the last page, or with a stale link.
          <EmptyState
            title="This page is empty"
            actions={<Button onClick={() => setPageParams({ page: 1 })}>Back to the first page</Button>}
          />
        ) : requests.data.data.length === 0 ? (
          <EmptyState
            title="No consumption found"
            description="Record a first request, or load the demo dataset. Demo data is always labelled as such."
            actions={
              <>
                <DemoLoadButton />
                <Button onClick={() => setDialog({ kind: 'create' })}>Add consumption</Button>
              </>
            }
          />
        ) : (
          <div className={`flex flex-col gap-4 ${requests.isPlaceholderData ? 'opacity-60' : ''}`}>
            <div className="-mx-4 -mt-4">
              <RequestsTable
                rows={requests.data.data}
                sort={page.sort}
                order={page.order}
                onSort={(sort: SortField, order: SortOrder) => setPageParams({ sort, order, page: 1 })}
                onView={(row) => setDialog({ kind: 'view', row })}
                onEdit={(row) => setDialog({ kind: 'edit', row })}
                onDelete={(row) => setDialog({ kind: 'delete', row })}
              />
            </div>
            <Pagination
              page={requests.data.pagination.page}
              totalPages={requests.data.pagination.totalPages}
              total={requests.data.pagination.total}
              limit={requests.data.pagination.limit}
              onPageChange={(next) => setPageParams({ page: next })}
              onLimitChange={(limit) => setPageParams({ limit, page: 1 })}
            />
          </div>
        )}
      </Panel>

      {dialog?.kind === 'create' && <RequestFormModal onClose={closeDialog} />}
      {dialog?.kind === 'edit' && <RequestFormModal editing={dialog.row} onClose={closeDialog} />}
      {dialog?.kind === 'view' && (
        <RequestDetailsModal request={dialog.row} onClose={closeDialog} onEdit={() => setDialog({ kind: 'edit', row: dialog.row })} />
      )}
      {dialog?.kind === 'delete' && <DeleteRequestModal request={dialog.row} onClose={closeDialog} />}
    </>
  )
}

/** Paging read from the URL; invalid values fall back to the backend defaults. */
function readPage(params: URLSearchParams): PageQuery {
  const positive = (raw: string | null, fallback: number) => {
    const value = Number(raw)
    return Number.isInteger(value) && value >= 1 ? value : fallback
  }
  const sort = SORT_FIELDS.find((field) => field === params.get('sort')) ?? 'occurredAt'
  return {
    page: positive(params.get('page'), 1),
    limit: Math.min(positive(params.get('limit'), DEFAULT_LIMIT), 100),
    sort,
    order: params.get('order') === 'asc' ? 'asc' : 'desc',
  }
}
