import { test } from 'node:test'
import assert from 'node:assert/strict'
import { readFile, mkdir, writeFile } from 'node:fs/promises'
import { dirname, resolve, relative } from 'node:path'
import { pathToFileURL } from 'node:url'
import ts from 'typescript'
import { JSDOM } from 'jsdom'

// Compile the real components using the already installed TypeScript compiler. No application mocks.
const project = resolve('.')
const output = resolve('node_modules/.cache/tokenscope-react-tests')
const visited = new Set()
async function compile(source) {
  const target = resolve(output, relative(resolve('src'), source)).replace(/\.tsx?$/, '.js')
  if (visited.has(source)) return target
  visited.add(source)
  const raw = await readFile(source, 'utf8')
  let code = ts.transpileModule(raw, { compilerOptions: {
    module: ts.ModuleKind.ESNext, target: ts.ScriptTarget.ES2022, jsx: ts.JsxEmit.ReactJSX,
  } }).outputText
  const imports = [...code.matchAll(/from ['"](\.[^'"]+)['"]/g)]
  for (const match of imports) {
    const base = resolve(dirname(source), match[1])
    let dependency
    for (const suffix of ['.ts', '.tsx']) {
      try { await readFile(base + suffix); dependency = base + suffix; break } catch { /* try next extension */ }
    }
    if (!dependency) throw new Error(`Missing test dependency ${base}`)
    await compile(dependency)
    code = code.replaceAll(`'${match[1]}'`, `'${match[1]}.js'`).replaceAll(`"${match[1]}"`, `"${match[1]}.js"`)
  }
  await mkdir(dirname(target), { recursive: true })
  await writeFile(target, code)
  return target
}
const dom = new JSDOM('<div id="root"></div>', { url: 'http://localhost/?period=all&projectId=existing' })
Object.assign(globalThis, { window: dom.window, document: dom.window.document, IS_REACT_ACT_ENVIRONMENT: true })
Object.defineProperty(globalThis, 'navigator', { value: dom.window.navigator, configurable: true })
const { createElement, act } = await import('react')
const { createRoot } = await import('react-dom/client')
const { QueryClient, QueryClientProvider } = await import('@tanstack/react-query')
const { TelemetryPanel } = await import(pathToFileURL(await compile(resolve(project, 'src/features/settings/TelemetryPanel.tsx'))))
const { LiveIndicator } = await import(pathToFileURL(await compile(resolve(project, 'src/features/dashboard/LiveIndicator.tsx'))))

async function render(component, client) {
  const host = document.createElement('div')
  document.body.append(host)
  const root = createRoot(host)
  await act(async () => root.render(createElement(QueryClientProvider, { client }, createElement(component))))
  return { host, async close() { await act(async () => root.unmount()); host.remove(); client.clear() } }
}
async function settle(predicate) {
  for (let turn = 0; turn < 30 && !predicate(); turn++) {
    await act(async () => { await new Promise(resolve => setTimeout(resolve, 0)) })
  }
  assert.ok(predicate(), 'Expected DOM state was not reached')
}

test('Settings switches reception for the signed-in user and shows CLI settings with their token', async () => {
  let enabled = false
  let reject = false
  const writes = []
  const previous = globalThis.fetch
  const json = (value, status = 200) => new Response(JSON.stringify(value), { status })
  globalThis.fetch = async (url, init = {}) => {
    if (init.method === 'PUT') {
      writes.push(init)
      if (reject) return json({ error: { code: 'DATABASE_UNAVAILABLE', message: 'Storage is unavailable', details: {} } }, 503)
      enabled = JSON.parse(init.body).enabled
      return json({})
    }
    switch (url) {
      case '/api/v1/telemetry/status': return json({ enabled, lastClaude: '2026-12-06T12:00:00Z', lastCodex: null })
      case '/api/v1/auth/me': return json({ id: 'u1', username: 'alice', telemetryToken: 'tok_fixture' })
      case '/api/v1/projects': return json([{ id: 'p-alpha', name: 'Alpha', slug: 'alpha', description: null, localPath: null, createdAt: '2026-12-01T00:00:00Z' }])
      default: return json([])
    }
  }
  const client = new QueryClient({ defaultOptions: { queries: { retry: false }, mutations: { retry: false } } })
  const view = await render(TelemetryPanel, client)
  try {
    await settle(() => view.host.textContent.includes('Reception is off') && view.host.textContent.includes('tok_fixture'))
    assert.match(view.host.textContent, /Claude Code: last record received/)
    assert.match(view.host.textContent, /Codex: nothing received yet/)
    assert.match(view.host.textContent, /Authorization=Bearer tok_fixture/)
    assert.doesNotMatch(view.host.textContent, /OTEL_RESOURCE_ATTRIBUTES/)

    const select = view.host.querySelector('select')
    await settle(() => select.options.length === 2)
    await act(async () => {
      Object.getOwnPropertyDescriptor(dom.window.HTMLSelectElement.prototype, 'value').set.call(select, 'p-alpha')
      select.dispatchEvent(new dom.window.Event('change', { bubbles: true }))
    })
    assert.match(view.host.textContent, /tokenscope\.project_id=p-alpha/)
    assert.match(view.host.textContent, /\.claude\/settings\.local\.json/)
    assert.match(view.host.textContent, /one channel per tool/)

    await act(async () => view.host.querySelector('button').click())
    await settle(() => view.host.textContent.includes('Reception is on'))
    assert.deepEqual(JSON.parse(writes[0].body), { enabled: true })
    assert.equal(writes[0].headers.Authorization, undefined)
    assert.equal(dom.window.localStorage.length, 0)

    reject = true
    await act(async () => view.host.querySelector('button').click())
    await settle(() => view.host.textContent.includes('Database unavailable'))
    assert.match(view.host.textContent, /Reception is on/)
  } finally { await view.close(); globalThis.fetch = previous }
})

test('Live connects, coalesces notifications, polls on failure and cleans up without changing URL', async (context) => {
  context.mock.timers.enable({ apis: ['setTimeout'] })
  let stream
  class Source {
    listeners = new Map()
    closed = false
    constructor() { stream = this }
    addEventListener(name, callback) { this.listeners.set(name, callback) }
    close() { this.closed = true }
  }
  globalThis.EventSource = Source
  const previousInterval = window.setInterval
  const previousClear = window.clearInterval
  let poll
  let cleared = 0
  window.setInterval = (callback, delay) => { assert.equal(delay, 30000); poll = callback; return 42 }
  window.clearInterval = () => { cleared++ }
  const client = new QueryClient()
  const invalidations = []
  client.invalidateQueries = async (filter) => { invalidations.push(filter.queryKey) }
  const originalUrl = window.location.href
  const view = await render(LiveIndicator, client)
  try {
    assert.match(view.host.textContent, /polling/)
    await act(async () => stream.onopen())
    assert.match(view.host.textContent, /connected/)
    assert.equal(cleared, 1)
    const before = invalidations.length
    await act(async () => {
      for (let i = 0; i < 50; i++) stream.listeners.get('usage-changed')()
      context.mock.timers.tick(250)
    })
    assert.equal(invalidations.length, before + 2)
    await act(async () => stream.onerror())
    assert.match(view.host.textContent, /polling/)
    await act(async () => poll())
    assert.deepEqual(invalidations.at(-1), ['usage'])
    await act(async () => stream.onopen())
    assert.match(view.host.textContent, /connected/)
    assert.equal(window.location.href, originalUrl)
  } finally {
    await view.close()
    assert.equal(stream.closed, true)
    window.setInterval = previousInterval
    window.clearInterval = previousClear
    delete globalThis.EventSource
  }
})
