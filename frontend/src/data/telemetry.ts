import { getJson, sendJson } from './httpClient'

export interface TelemetryStatus {
  enabled: boolean
  lastClaude: string | null
  lastCodex: string | null
  credentialConfigured: boolean
}
export function telemetryStatus(): Promise<TelemetryStatus> {
  return getJson('/telemetry/status')
}
export async function setTelemetry(enabled: boolean, token: string): Promise<void> {
  await sendJson('PUT', '/telemetry/settings', { enabled }, { Authorization: `Bearer ${token}` })
}
