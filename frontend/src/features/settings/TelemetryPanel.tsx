import { useState } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Button } from '../../components/Button'
import { Field, Select } from '../../components/Field'
import { Panel } from '../../components/Panel'
import { ErrorState, InlineError, LoadingState } from '../../components/States'
import { describeError } from '../../data/apiError'
import { setTelemetry, telemetryStatus } from '../../data/telemetry'
import { formatDateTime } from '../../lib/format'
import { useSession } from '../auth/useSession'
import { useCatalog } from '../filters/useCatalog'

const TELEMETRY_STATUS_KEY = ['telemetry', 'status'] as const

/**
 * Collector address shown to the user, fixed when the interface is built (`VITE_OTLP_ENDPOINT`,
 * for example `https://example.org/otlp` behind a reverse proxy). Without it: the local Collector
 * started with `docker compose --profile telemetry`. `env` is absent outside Vite (node tests).
 */
const COLLECTOR: string = import.meta.env?.VITE_OTLP_ENDPOINT || 'http://127.0.0.1:4318'

function claudeConfig(token: string, projectId: string): string {
  const lines = [
    'export CLAUDE_CODE_ENABLE_TELEMETRY=1',
    'export OTEL_LOGS_EXPORTER=otlp',
    'export OTEL_EXPORTER_OTLP_PROTOCOL=http/protobuf',
    `export OTEL_EXPORTER_OTLP_ENDPOINT=${COLLECTOR}`,
    `export OTEL_EXPORTER_OTLP_HEADERS="Authorization=Bearer ${token}"`,
  ]
  if (projectId) lines.push(`export OTEL_RESOURCE_ATTRIBUTES=tokenscope.project_id=${projectId}`)
  return lines.join('\n')
}

/** Per-repository form: only the project changes, the token and endpoint stay in the global settings. */
function claudeRepositoryConfig(projectId: string): string {
  return JSON.stringify({ env: { OTEL_RESOURCE_ATTRIBUTES: `tokenscope.project_id=${projectId}` } }, null, 2)
}

function codexConfig(token: string): string {
  return `[otel]
log_user_prompt = false
exporter = { otlp-http = { endpoint = "${COLLECTOR}/v1/logs", protocol = "binary", headers = { "Authorization" = "Bearer ${token}" } } }`
}

function lastSeen(value: string | null): string {
  return value ? `last record received ${formatDateTime(value)}` : 'nothing received yet'
}

/** Per-user switch and the CLI settings that send telemetry to this account. */
export function TelemetryPanel() {
  const client = useQueryClient()
  const { data: user } = useSession()
  const { projects } = useCatalog()
  const [projectId, setProjectId] = useState('')
  const status = useQuery({ queryKey: TELEMETRY_STATUS_KEY, queryFn: telemetryStatus, refetchInterval: 10_000 })
  const toggle = useMutation({
    mutationFn: setTelemetry,
    onSuccess: () => client.invalidateQueries({ queryKey: TELEMETRY_STATUS_KEY }),
  })

  if (status.isPending) return <Panel title="Telemetry"><LoadingState /></Panel>
  if (status.isError) return <Panel title="Telemetry"><ErrorState problem={describeError(status.error)} /></Panel>
  const { enabled, lastClaude, lastCodex } = status.data

  return (
    <Panel
      title="Telemetry"
      description="Receive Claude Code and Codex usage as it happens, into your account only."
      actions={
        <Button variant={enabled ? 'secondary' : 'primary'} disabled={toggle.isPending} onClick={() => toggle.mutate(!enabled)}>
          {enabled ? 'Turn off' : 'Turn on'}
        </Button>
      }
    >
      <div className="flex flex-col gap-4 text-sm">
        <p>
          Reception is <strong>{enabled ? 'on' : 'off'}</strong>. Claude Code: {lastSeen(lastClaude)}. Codex: {lastSeen(lastCodex)}.
        </p>
        {toggle.isError && <InlineError problem={describeError(toggle.error)} />}
        <Field
          label="Project for Claude Code records"
          hint="Telemetry does not carry the working directory: without a project, records go to your “Telemetry” project, as do Codex records. Pick the project the local import created for a repository to keep that repository in one project."
        >
          <Select
            value={projectId}
            onValueChange={setProjectId}
            placeholder="Telemetry (default)"
            options={projects.map((project) => ({ value: project.id, label: project.name }))}
          />
        </Field>
        {user && (
          <>
            <div>
              <p className="mb-1 font-medium">Claude Code: shell settings, before starting a session</p>
              <pre className="overflow-x-auto rounded-md bg-zinc-100 p-3 text-xs dark:bg-zinc-800">{claudeConfig(user.telemetryToken, projectId)}</pre>
            </div>
            {projectId && (
              <div>
                <p className="mb-1 font-medium">Claude Code, one repository: .claude/settings.local.json at its root</p>
                <pre className="overflow-x-auto rounded-md bg-zinc-100 p-3 text-xs dark:bg-zinc-800">{claudeRepositoryConfig(projectId)}</pre>
              </div>
            )}
            <div>
              <p className="mb-1 font-medium">Codex: ~/.codex/config.toml</p>
              <pre className="overflow-x-auto rounded-md bg-zinc-100 p-3 text-xs dark:bg-zinc-800">{codexConfig(user.telemetryToken)}</pre>
            </div>
          </>
        )}
        <p className="text-xs text-zinc-500 dark:text-zinc-400">
          These settings contain your telemetry token: keep them private. Start the Collector with{' '}
          <code>docker compose --profile telemetry up -d</code>. Leave prompt, response and tool-detail logging disabled.
          Telemetry and the local session import report the same calls: use one channel per tool, or a call is counted twice.
          Rows are labelled “(telemetry)” or “(local import)”. Details in docs/telemetry.md.
        </p>
      </div>
    </Panel>
  )
}
