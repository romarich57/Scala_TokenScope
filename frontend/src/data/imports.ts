import { getJson, sendJson } from './httpClient'
import type { DemoReport, ImportReport, ImportStatus } from './types'

/** POST /demo/load: explicit loading of the DEMO-labelled dataset (PRD FR-09), never automatic. */
export function loadDemoData(): Promise<DemoReport> {
  return sendJson('POST', '/demo/load')
}

/** POST /imports/local: scans the local Claude Code and Codex sessions (PRD FR-11). */
export function runLocalImport(): Promise<ImportReport> {
  return sendJson('POST', '/imports/local')
}

export function getImportStatus(): Promise<ImportStatus> {
  return getJson('/imports/local/status')
}
