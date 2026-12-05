import { Field, TextInput } from '../../components/Field'
import { PRICE_KEYS, type PricingValues } from './pricingForm'

const LABELS: Record<keyof PricingValues, string> = {
  inputPricePerMillion: 'Input',
  outputPricePerMillion: 'Output',
  cacheReadPricePerMillion: 'Cache read',
  cacheWritePricePerMillion: 'Cache write',
}

export function PricingFields({ values, onChange }: { values: PricingValues; onChange: (values: PricingValues) => void }) {
  return (
    <fieldset className="grid gap-3 rounded-md border border-zinc-200 p-3 sm:grid-cols-2 dark:border-zinc-800">
      <legend className="px-1 text-xs text-zinc-500">
        Prices in US dollars per million tokens. Leave everything empty if the pricing is unknown.
      </legend>
      {PRICE_KEYS.map((key) => (
        <Field key={key} label={`${LABELS[key]} ($ / 1M tokens)`}>
          <TextInput
            inputMode="decimal"
            placeholder={key.startsWith('cache') ? 'Unknown' : '0.00'}
            value={values[key]}
            onChange={(event) => onChange({ ...values, [key]: event.target.value })}
          />
        </Field>
      ))}
    </fieldset>
  )
}
