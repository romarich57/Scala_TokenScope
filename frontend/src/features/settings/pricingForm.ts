import type { PricingInput } from '../../data/catalog'
import type { Pricing } from '../../data/types'

export const PRICE_KEYS = [
  'inputPricePerMillion',
  'outputPricePerMillion',
  'cacheReadPricePerMillion',
  'cacheWritePricePerMillion',
] as const satisfies readonly (keyof Pricing)[]

export type PricingValues = Record<(typeof PRICE_KEYS)[number], string>

export function pricingValues(pricing: Pricing | null): PricingValues {
  return {
    inputPricePerMillion: pricing?.inputPricePerMillion ?? '',
    outputPricePerMillion: pricing?.outputPricePerMillion ?? '',
    cacheReadPricePerMillion: pricing?.cacheReadPricePerMillion ?? '',
    cacheWritePricePerMillion: pricing?.cacheWritePricePerMillion ?? '',
  }
}

/**
 * Prices are sent as the typed decimal strings, so no float rounding happens in the browser.
 * All fields empty means "pricing unknown" (null); the backend validates the rest.
 */
export function toPricingInput(values: PricingValues): PricingInput | null {
  const entries = PRICE_KEYS.map((key) => [key, values[key].trim()] as const).filter(([, value]) => value !== '')
  return entries.length === 0 ? null : Object.fromEntries(entries)
}
