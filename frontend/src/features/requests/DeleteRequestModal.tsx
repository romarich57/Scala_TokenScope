import { useState } from 'react'
import { Button } from '../../components/Button'
import { Modal } from '../../components/Modal'
import { InlineError } from '../../components/States'
import { ApiError, describeError } from '../../data/apiError'
import { getRequest } from '../../data/requests'
import type { AIRequest } from '../../data/types'
import { formatCost, formatDateTime } from '../../lib/format'
import { useRequestMutations } from './useRequestMutations'

/** Explicit confirmation before a deletion (PRD §7.5), guarded by the row version. */
export function DeleteRequestModal({ request, onClose }: { request: AIRequest; onClose: () => void }) {
  const { remove } = useRequestMutations()
  const [current, setCurrent] = useState(request)
  const [reloadError, setReloadError] = useState<unknown>(null)
  const conflict = remove.error instanceof ApiError && remove.error.isVersionConflict

  /** The row changed since it was displayed: show the stored version before asking again. */
  async function reloadLatest() {
    setReloadError(null)
    try {
      setCurrent(await getRequest(current.id))
      remove.reset()
    } catch (error) {
      setReloadError(error)
    }
  }

  return (
    <Modal
      open
      title="Delete this consumption?"
      onClose={onClose}
      footer={
        <>
          <Button variant="ghost" onClick={onClose}>
            Cancel
          </Button>
          <Button
            variant="danger"
            disabled={remove.isPending || conflict}
            onClick={() => remove.mutate({ id: current.id, version: current.version }, { onSuccess: onClose })}
          >
            {remove.isPending ? 'Deleting…' : 'Delete'}
          </Button>
        </>
      }
    >
      <div className="flex flex-col gap-3 text-sm">
        <p>
          The consumption of <span className="font-medium">{current.modelName}</span> for{' '}
          <span className="font-medium">{current.projectName}</span> on {formatDateTime(current.occurredAt)} (
          {formatCost(current.costUsd)}) will be permanently removed, and the statistics will be updated.
        </p>
        {remove.isError && (
          <InlineError
            problem={describeError(remove.error)}
            action={conflict && <Button onClick={() => void reloadLatest()}>Reload latest version</Button>}
          />
        )}
        {reloadError !== null && <InlineError problem={describeError(reloadError)} />}
      </div>
    </Modal>
  )
}
