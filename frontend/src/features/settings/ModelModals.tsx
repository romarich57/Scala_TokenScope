import { useState } from 'react'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { Button } from '../../components/Button'
import { Field, Select, TextInput } from '../../components/Field'
import { Modal } from '../../components/Modal'
import { InlineError } from '../../components/States'
import { describeError } from '../../data/apiError'
import { createModel, updateModelPricing } from '../../data/catalog'
import type { Model, Provider } from '../../data/types'
import { catalogKeys } from '../filters/useCatalog'
import { PricingFields } from './PricingFields'
import { pricingValues, toPricingInput, type PricingValues } from './pricingForm'

const HISTORY_NOTE = 'Recorded consumptions keep the prices they were recorded with; only new ones use these.'

/** Changes a model's prices, or makes them unknown. Historical costs are not affected. */
export function EditPricingModal({ model, onClose }: { model: Model; onClose: () => void }) {
  const client = useQueryClient()
  const [values, setValues] = useState<PricingValues>(() => pricingValues(model.pricing))
  const save = useMutation({
    mutationFn: () => updateModelPricing(model.id, toPricingInput(values)),
    onSuccess: async () => {
      await client.invalidateQueries({ queryKey: catalogKeys.models })
      onClose()
    },
  })

  return (
    <Modal
      open
      title={`Pricing of ${model.name}`}
      onClose={onClose}
      footer={
        <>
          <Button variant="ghost" onClick={onClose}>
            Cancel
          </Button>
          <Button variant="primary" onClick={() => save.mutate()} disabled={save.isPending}>
            {save.isPending ? 'Saving…' : 'Save pricing'}
          </Button>
        </>
      }
    >
      <div className="flex flex-col gap-4">
        {save.isError && <InlineError problem={describeError(save.error)} />}
        <p className="font-mono text-xs text-zinc-500">
          {model.providerSlug}/{model.modelIdentifier}
        </p>
        <PricingFields values={values} onChange={setValues} />
        <p className="text-xs text-zinc-500">{HISTORY_NOTE}</p>
      </div>
    </Modal>
  )
}

/** Adds a model to an existing provider, with optional prices. */
export function AddModelModal({ providers, onClose }: { providers: Provider[]; onClose: () => void }) {
  const client = useQueryClient()
  const [providerId, setProviderId] = useState(providers[0]?.id ?? '')
  const [name, setName] = useState('')
  const [identifier, setIdentifier] = useState('')
  const [prices, setPrices] = useState<PricingValues>(() => pricingValues(null))
  const create = useMutation({
    mutationFn: () =>
      createModel({
        providerId,
        name: name.trim(),
        modelIdentifier: identifier.trim(),
        pricing: toPricingInput(prices) ?? undefined,
      }),
    onSuccess: async () => {
      await client.invalidateQueries({ queryKey: catalogKeys.models })
      onClose()
    },
  })
  const ready = providerId && name.trim() && identifier.trim()

  return (
    <Modal
      open
      size="lg"
      title="Add model"
      onClose={onClose}
      footer={
        <>
          <Button variant="ghost" onClick={onClose}>
            Cancel
          </Button>
          <Button variant="primary" onClick={() => create.mutate()} disabled={create.isPending || !ready}>
            {create.isPending ? 'Adding…' : 'Add model'}
          </Button>
        </>
      }
    >
      <div className="flex flex-col gap-4">
        {create.isError && <InlineError problem={describeError(create.error)} />}
        <div className="grid gap-4 sm:grid-cols-3">
          <Field label="Provider">
            <Select
              value={providerId}
              options={providers.map((p) => ({ value: p.id, label: p.name }))}
              onValueChange={setProviderId}
            />
          </Field>
          <Field label="Display name">
            <TextInput value={name} onChange={(e) => setName(e.target.value)} placeholder="GPT-5 mini" />
          </Field>
          <Field label="Technical identifier" hint="As sent to the provider's API.">
            <TextInput value={identifier} onChange={(e) => setIdentifier(e.target.value)} placeholder="gpt-5-mini" />
          </Field>
        </div>
        <PricingFields values={prices} onChange={setPrices} />
      </div>
    </Modal>
  )
}
