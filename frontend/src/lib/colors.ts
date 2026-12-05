// One fixed colour per provider, so a provider looks the same in every chart and badge (PRD §7.2).

const PROVIDER_COLORS: Record<string, string> = {
  anthropic: '#d97757',
  openai: '#10a37f',
  google: '#4285f4',
  mistral: '#f59e0b',
  deepseek: '#6366f1',
  local: '#71717a',
}

/** Used for providers added after the default catalogue, picked from the slug so it is stable. */
const FALLBACK_COLORS = ['#0ea5e9', '#a855f7', '#ec4899', '#14b8a6', '#84cc16', '#f43f5e']

export function providerColor(slug: string): string {
  const known = PROVIDER_COLORS[slug]
  if (known) return known
  let hash = 0
  for (const char of slug) hash = (hash * 31 + char.charCodeAt(0)) >>> 0
  return FALLBACK_COLORS[hash % FALLBACK_COLORS.length] ?? '#71717a'
}

/** Series colours for charts that are not split by provider. */
export const SERIES_COLORS = {
  input: '#6366f1',
  output: '#14b8a6',
  cacheRead: '#a1a1aa',
  cacheWrite: '#f59e0b',
  cost: '#6366f1',
  error: '#ef4444',
} as const

/** Palette for categories without their own colour (projects). */
const CATEGORY_COLORS = ['#6366f1', '#14b8a6', '#f59e0b', '#ec4899', '#0ea5e9', '#84cc16', '#a855f7', '#f43f5e']

export function categoryColor(index: number): string {
  return CATEGORY_COLORS[index % CATEGORY_COLORS.length] ?? '#6366f1'
}
