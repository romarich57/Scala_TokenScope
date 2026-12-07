/** Notifications contain no request data. Coalesce bursts while keeping reconnect refetch immediate. */
export function subscribeTelemetry(onChange: () => void, onState: (live: boolean) => void): () => void {
  const stream = new EventSource('/api/v1/telemetry/events')
  let pending: ReturnType<typeof setTimeout> | undefined
  stream.onopen = () => { onState(true); onChange() }
  stream.onerror = () => onState(false)
  stream.addEventListener('usage-changed', () => {
    if (pending !== undefined) return
    pending = setTimeout(() => { pending = undefined; onChange() }, 250)
  })
  return () => {
    stream.close()
    if (pending !== undefined) clearTimeout(pending)
  }
}
