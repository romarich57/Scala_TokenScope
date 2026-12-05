import { getJson, toQueryString } from './httpClient'
import type { ProjectStats, RankingMetric, RequestFilters, StatsReport, TopResponse } from './types'

/** GET /stats: totals, daily series and breakdowns computed by the backend from one snapshot. */
export function getStats(filters: RequestFilters): Promise<StatsReport> {
  return getJson(`/stats${toQueryString({ ...filters })}`)
}

export function getTopModels(filters: RequestFilters, metric: RankingMetric, n: number): Promise<TopResponse> {
  return getJson(`/stats/top${toQueryString({ ...filters, metric, n })}`)
}

/** GET /stats/projects: every project, including those without matching consumptions. */
export function getProjectStats(filters: RequestFilters): Promise<ProjectStats[]> {
  return getJson(`/stats/projects${toQueryString({ ...filters })}`)
}
