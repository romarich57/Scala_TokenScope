import type { QueryClient } from '@tanstack/react-query'

/**
 * Cache keys of everything derived from the consumptions. They share the ['usage'] root so a
 * single invalidation refreshes the history, the statistics and the project totals (PRD §7.9).
 */
export const usageKeys = {
  all: ['usage'] as const,
  requests: (...args: unknown[]) => ['usage', 'requests', ...args] as const,
  stats: (...args: unknown[]) => ['usage', 'stats', ...args] as const,
  top: (...args: unknown[]) => ['usage', 'top', ...args] as const,
  projectStats: (...args: unknown[]) => ['usage', 'projectStats', ...args] as const,
}

/** Called after any successful write: the backend is the source of truth, so everything reloads. */
export function invalidateUsage(client: QueryClient): Promise<void> {
  return client.invalidateQueries({ queryKey: usageKeys.all })
}
