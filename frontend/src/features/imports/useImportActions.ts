import { useMutation, useQueryClient } from '@tanstack/react-query'
import { loadDemoData, runLocalImport } from '../../data/imports'
import { catalogKeys } from '../filters/useCatalog'
import { invalidateUsage } from '../queryKeys'

export const IMPORT_STATUS_KEY = ['imports', 'status'] as const

/** Both actions can create projects and models, so the catalogue reloads with the usage data. */
function useRefreshAfterWrite() {
  const client = useQueryClient()
  return async () => {
    await Promise.all([invalidateUsage(client), client.invalidateQueries({ queryKey: catalogKeys.all })])
  }
}

export function useLocalImport() {
  const client = useQueryClient()
  const refresh = useRefreshAfterWrite()
  return useMutation({
    mutationFn: runLocalImport,
    onSuccess: refresh,
    // Success or failure, the import state (running, last report) has changed.
    onSettled: () => client.invalidateQueries({ queryKey: IMPORT_STATUS_KEY }),
  })
}

export function useDemoLoad() {
  const refresh = useRefreshAfterWrite()
  return useMutation({ mutationFn: loadDemoData, onSuccess: refresh })
}
