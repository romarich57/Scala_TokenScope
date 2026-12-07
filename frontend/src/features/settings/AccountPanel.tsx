import { useState } from 'react'
import { Check, Copy } from 'lucide-react'
import { Button } from '../../components/Button'
import { Panel } from '../../components/Panel'
import { useSession } from '../auth/useSession'

/** The signed-in account and its personal telemetry token. */
export function AccountPanel() {
  const { data: user } = useSession()
  const [copied, setCopied] = useState(false)
  if (!user) return null

  const copy = async () => {
    await navigator.clipboard.writeText(user.telemetryToken)
    setCopied(true)
  }

  return (
    <Panel title="Account" description={`Signed in as ${user.username}.`}>
      <p className="mb-2 text-sm text-zinc-600 dark:text-zinc-400">
        Telemetry token: it identifies your account when your tools send telemetry. Keep it private.
      </p>
      <div className="flex flex-wrap items-center gap-2">
        <code className="rounded-md bg-zinc-100 px-2.5 py-1.5 font-mono text-sm dark:bg-zinc-800">
          {user.telemetryToken}
        </code>
        <Button onClick={copy} icon={copied ? <Check className="size-4" /> : <Copy className="size-4" />}>
          {copied ? 'Copied' : 'Copy'}
        </Button>
      </div>
    </Panel>
  )
}
