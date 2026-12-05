import { useMutation, useQueryClient } from '@tanstack/react-query'
import { createRequest, deleteRequest, updateRequest } from '../../data/requests'
import type { CreateRequestBody, UpdateRequestBody } from '../../data/types'
import { invalidateUsage } from '../queryKeys'

/**
 * Writes on consumptions. After a success the history and every dependent statistic reload from
 * the backend (PRD §7.9); the filters are in the URL, so they are kept.
 */
export function useRequestMutations() {
  const client = useQueryClient()
  const refresh = () => invalidateUsage(client)

  const create = useMutation({
    mutationFn: (body: CreateRequestBody) => createRequest(body),
    onSuccess: refresh,
  })
  const update = useMutation({
    mutationFn: ({ id, body }: { id: string; body: UpdateRequestBody }) => updateRequest(id, body),
    onSuccess: refresh,
  })
  const remove = useMutation({
    mutationFn: ({ id, version }: { id: string; version: number }) => deleteRequest(id, version),
    onSuccess: refresh,
  })

  return { create, update, remove }
}
