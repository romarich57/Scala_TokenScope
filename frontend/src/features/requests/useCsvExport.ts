import { useMutation } from '@tanstack/react-query'
import { exportRequestsCsv } from '../../data/requests'
import type { RequestFilters } from '../../data/types'
import { saveFile } from '../../lib/download'

/** Downloads the CSV export of every consumption matching the filters (PRD FR-08). */
export function useCsvExport() {
  return useMutation({
    mutationFn: (filters: RequestFilters) => exportRequestsCsv(filters),
    onSuccess: ({ blob, filename }) => saveFile(blob, filename),
  })
}
