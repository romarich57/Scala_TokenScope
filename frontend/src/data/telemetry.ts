import { getJson, sendJson } from './httpClient'

/** Telemetry reception of the signed-in user (session cookie). */
export interface TelemetryStatus {
  enabled: boolean
  /** Last accepted record per tool, or null: not a proof that the CLI is configured. */
  lastClaude: string | null
  lastCodex: string | null
}

export function telemetryStatus(): Promise<TelemetryStatus> {
  return getJson('/telemetry/status')
}

export async function setTelemetry(enabled: boolean): Promise<void> {
  await sendJson('PUT', '/telemetry/settings', { enabled })
}
