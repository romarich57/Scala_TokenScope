import { Database } from 'lucide-react'
import { Button } from '../../components/Button'
import { InlineError } from '../../components/States'
import { describeError } from '../../data/apiError'
import { formatInteger } from '../../lib/format'
import { useDemoLoad } from './useImportActions'

/**
 * Explicit loading of the demo dataset (PRD FR-09). Demo rows carry the DEMO source and are
 * labelled as such everywhere, so they are never mistaken for real usage.
 */
export function DemoLoadButton() {
  const demo = useDemoLoad()
  return (
    <div className="flex flex-col items-center gap-2">
      <Button variant="primary" onClick={() => demo.mutate()} disabled={demo.isPending} icon={<Database className="size-4" />}>
        {demo.isPending ? 'Loading demo data…' : 'Load demo data'}
      </Button>
      {demo.isSuccess && (
        <p className="text-xs text-zinc-500">
          {formatInteger(demo.data.requestsInserted)} demo request(s) added, {formatInteger(demo.data.requestsSkipped)}{' '}
          already present.
        </p>
      )}
      {demo.isError && <InlineError problem={describeError(demo.error)} />}
    </div>
  )
}
