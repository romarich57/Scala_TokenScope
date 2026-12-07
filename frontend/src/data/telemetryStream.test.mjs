import { test } from 'node:test'
import assert from 'node:assert/strict'
import { readFile } from 'node:fs/promises'
import ts from 'typescript'
const source = await readFile(new URL('./telemetryStream.ts', import.meta.url), 'utf8')
const compiled = ts.transpileModule(source, { compilerOptions: { module: ts.ModuleKind.ESNext } }).outputText
const { subscribeTelemetry } = await import(`data:text/javascript,${encodeURIComponent(compiled)}`)

test('SSE invalidates after connection and reconnection, reports errors, and closes on unmount', (context) => {
  context.mock.timers.enable({ apis: ['setTimeout'] })
  let connection
  class Stream {
    handlers = new Map()
    closed = false
    constructor(url) { this.url = url; connection = this }
    addEventListener(name, callback) { this.handlers.set(name, callback) }
    close() { this.closed = true }
  }
  const previous = globalThis.EventSource
  globalThis.EventSource = Stream
  try {
    let changes = 0
    const states = []
    const close = subscribeTelemetry(() => changes++, state => states.push(state))
    assert.equal(connection.url, '/api/v1/telemetry/events')
    connection.onopen()
    connection.handlers.get('usage-changed')()
    connection.handlers.get('usage-changed')()
    context.mock.timers.tick(250)
    connection.onerror()
    connection.onopen()
    assert.equal(changes, 3)
    assert.deepEqual(states, [true, false, true])
    close()
    assert.equal(connection.closed, true)
  } finally { globalThis.EventSource = previous }
})
