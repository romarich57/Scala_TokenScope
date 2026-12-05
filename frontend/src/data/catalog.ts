import { getJson, sendJson, toQueryString } from './httpClient'
import type { Model, Pricing, Project, Provider } from './types'

export function listProjects(): Promise<Project[]> {
  return getJson('/projects')
}

export function createProject(body: { name: string; slug?: string; description?: string }): Promise<Project> {
  return sendJson('POST', '/projects', body)
}

export function listProviders(): Promise<Provider[]> {
  return getJson('/providers')
}

export function listModels(providerId?: string): Promise<Model[]> {
  return getJson(`/models${toQueryString({ providerId })}`)
}

/** Prices are decimal strings in dollars per million tokens; omitted cache prices stay unknown. */
export type PricingInput = Partial<Record<keyof Pricing, string>>

export function createModel(body: {
  providerId: string
  name: string
  modelIdentifier: string
  pricing?: PricingInput
}): Promise<Model> {
  return sendJson('POST', '/models', body)
}

/** `null` makes the pricing unknown. Recorded consumptions keep their own price snapshot. */
export function updateModelPricing(id: string, pricing: PricingInput | null): Promise<Model> {
  return sendJson('PATCH', `/models/${encodeURIComponent(id)}/pricing`, { pricing })
}
