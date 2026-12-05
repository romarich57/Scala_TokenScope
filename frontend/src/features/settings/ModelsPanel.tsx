import { useState } from 'react'
import { Info, Pencil, Plus, TriangleAlert } from 'lucide-react'
import { ProviderDot } from '../../components/Badges'
import { Button } from '../../components/Button'
import { Panel } from '../../components/Panel'
import { ErrorState, LoadingState } from '../../components/States'
import { describeError } from '../../data/apiError'
import type { Model } from '../../data/types'
import { formatPrice } from '../../lib/format'
import { useCatalog } from '../filters/useCatalog'
import { AddModelModal, EditPricingModal } from './ModelModals'

/** Providers, their models and prices (PRD §7.7). Models without pricing are highlighted. */
export function ModelsPanel() {
  const { providers, models, isLoading, error } = useCatalog()
  const [editing, setEditing] = useState<Model | null>(null)
  const [adding, setAdding] = useState(false)
  const unpriced = models.filter((m) => m.pricing === null).length

  return (
    <Panel
      title="Providers and models"
      description="Prices in US dollars per million tokens."
      actions={
        <Button onClick={() => setAdding(true)} disabled={providers.length === 0} icon={<Plus className="size-4" />}>
          Add model
        </Button>
      }
    >
      <div className="mb-4 flex flex-col gap-2">
        <p className="flex items-start gap-2 rounded-md bg-indigo-50 px-3 py-2 text-sm text-indigo-800 dark:bg-indigo-500/10 dark:text-indigo-300">
          <Info className="mt-0.5 size-4 shrink-0" />
          Changing a price does not change historical consumptions: each one keeps the prices it was recorded with.
        </p>
        {unpriced > 0 && (
          <p className="flex items-start gap-2 rounded-md bg-amber-50 px-3 py-2 text-sm text-amber-800 dark:bg-amber-500/10 dark:text-amber-300">
            <TriangleAlert className="mt-0.5 size-4 shrink-0" />
            {unpriced} model(s) have no known pricing, often created by a local import. Their consumptions have an unknown cost
            until a price is set.
          </p>
        )}
      </div>

      {isLoading ? (
        <LoadingState label="Loading the catalogue…" />
      ) : error ? (
        <ErrorState problem={describeError(error)} />
      ) : (
        <div className="-mx-4 -mb-4 overflow-x-auto">
          <table className="w-full text-sm">
            <thead className="text-xs text-zinc-500 dark:text-zinc-400">
              <tr className="border-b border-zinc-200 text-left dark:border-zinc-800">
                <th className="px-4 py-2 font-medium">Model</th>
                <th className="px-4 py-2 font-medium">Provider</th>
                {['Input', 'Output', 'Cache read', 'Cache write'].map((label) => (
                  <th key={label} className="px-4 py-2 text-right font-medium whitespace-nowrap">
                    {label} / 1M
                  </th>
                ))}
                <th className="px-4 py-2" />
              </tr>
            </thead>
            <tbody className="divide-y divide-zinc-100 dark:divide-zinc-800">
              {providers.flatMap((provider) =>
                models
                  .filter((m) => m.providerId === provider.id)
                  .map((model) => (
                    <tr key={model.id} className={model.pricing ? '' : 'bg-amber-50/60 dark:bg-amber-500/5'}>
                      <td className="px-4 py-2">
                        <p className="font-medium">{model.name}</p>
                        <p className="font-mono text-xs text-zinc-500">{model.modelIdentifier}</p>
                      </td>
                      <td className="px-4 py-2 whitespace-nowrap">
                        <ProviderDot slug={provider.slug} name={provider.name} />
                      </td>
                      {model.pricing ? (
                        <>
                          <PriceCell value={model.pricing.inputPricePerMillion} />
                          <PriceCell value={model.pricing.outputPricePerMillion} />
                          <PriceCell value={model.pricing.cacheReadPricePerMillion} />
                          <PriceCell value={model.pricing.cacheWritePricePerMillion} />
                        </>
                      ) : (
                        <td colSpan={4} className="px-4 py-2 text-right">
                          <span className="rounded bg-amber-100 px-1.5 py-0.5 text-xs font-medium text-amber-800 dark:bg-amber-500/20 dark:text-amber-300">
                            Pricing unknown
                          </span>
                        </td>
                      )}
                      <td className="px-4 py-2 text-right">
                        <Button variant="ghost" onClick={() => setEditing(model)} icon={<Pencil className="size-3.5" />}>
                          Pricing
                        </Button>
                      </td>
                    </tr>
                  )),
              )}
            </tbody>
          </table>
        </div>
      )}

      {editing && <EditPricingModal model={editing} onClose={() => setEditing(null)} />}
      {adding && <AddModelModal providers={providers} onClose={() => setAdding(false)} />}
    </Panel>
  )
}

function PriceCell({ value }: { value: string | null }) {
  return <td className="px-4 py-2 text-right font-mono tabular-nums">{formatPrice(value)}</td>
}
