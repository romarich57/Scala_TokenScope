import { useState } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { telemetryStatus, setTelemetry } from '../../data/telemetry'
import { Panel } from '../../components/Panel'
import { Button } from '../../components/Button'

export function TelemetryPanel() {
  const client = useQueryClient()
  const [token, setToken] = useState('')
  const status = useQuery({ queryKey: ['telemetry'], queryFn: telemetryStatus, refetchInterval: 10000 })
  const change = useMutation({
    mutationFn: (enabled: boolean) => setTelemetry(enabled, token),
    onSuccess: () => client.invalidateQueries({ queryKey: ['telemetry'] }),
  })
  return <Panel title="Real-time telemetry" description="Receiver activation is independent of CLI configuration.">
    <div className="space-y-3 text-sm">
      {status.isPending ? <p>Loading receiver status…</p> : status.isError ? <p role="alert">Receiver status unavailable.</p> : <>
        <p>Receiver: {status.data.enabled ? 'ON' : 'OFF'}</p>
        <p>Claude Code: {status.data.lastClaude ? `Last accepted: ${status.data.lastClaude}` : 'No accepted telemetry; configuration unverified'}</p>
        <p>Codex: {status.data.lastCodex ? `Last accepted: ${status.data.lastCodex}` : 'No accepted telemetry; configuration unverified'}</p>
        <label className="block">Receiver credential
          <input aria-label="Receiver credential" type="password" autoComplete="off" value={token} onChange={(e) => setToken(e.target.value)} className="ml-2 rounded border p-1" />
        </label>
        <Button disabled={!token || !status.data.credentialConfigured || change.isPending} onClick={() => change.mutate(!status.data.enabled)}>
          {status.data.enabled ? 'Disable receiver' : 'Enable receiver'}
        </Button>
      </>}
      {change.isError && <p role="alert">{change.error.message}</p>}
      {status.data && !status.data.credentialConfigured && <p role="alert">Set TELEMETRY_TOKEN on the backend and Collector before enabling reception.</p>}
      <details>
        <summary>Claude Code configuration (new session)</summary>
        <pre className="overflow-x-auto text-xs">{`export CLAUDE_CODE_ENABLE_TELEMETRY=1
export OTEL_LOGS_EXPORTER=otlp
export OTEL_EXPORTER_OTLP_PROTOCOL=http/protobuf
export OTEL_EXPORTER_OTLP_ENDPOINT=http://127.0.0.1:4318
export OTEL_RESOURCE_ATTRIBUTES=tokenscope.project_id=EXISTING_PROJECT_UUID`}</pre>
        <p>Replace EXISTING_PROJECT_UUID with the exact TokenScope project ID. No project is guessed from repository names. Leave prompt, response and tool-detail logging disabled.</p>
      </details>
      <p>CLI configuration must be applied on the host before starting a new session. TokenScope never edits personal configurations.</p>
      <p>Claude: enable CLAUDE_CODE_ENABLE_TELEMETRY and OTEL_LOGS_EXPORTER=otlp; target the local Collector. Set tokenscope.project_id in OTEL_RESOURCE_ATTRIBUTES to an existing project UUID.</p>
      <p>Codex 0.167: automatic ingestion is unavailable when completion logs omit a native request identity. Unsupported events are rejected. Configure [otel] exporter in ~/.codex/config.toml. Completions without a stable native request ID or explicit project metadata are rejected. See docs/telemetry.md for compatibility and limitations.</p>
    </div>
  </Panel>
}
