import { useEffect, useState } from 'react'
import { useQueryClient } from '@tanstack/react-query'
import { subscribeTelemetry } from '../../data/telemetryStream'
import { catalogKeys } from '../filters/useCatalog'
import { invalidateUsage } from '../queryKeys'

export function LiveIndicator() {
  const client = useQueryClient()
  const [live, setLive] = useState(false)
  useEffect(() => subscribeTelemetry(() => {
    void invalidateUsage(client)
    void client.invalidateQueries({ queryKey: catalogKeys.all })
  }, setLive), [client])
  useEffect(() => {
    if (live) return
    const timer = window.setInterval(() => { void invalidateUsage(client) }, 30000)
    return () => window.clearInterval(timer)
  }, [client, live])
  return <span role="status" className="text-xs text-zinc-500">{live ? 'Live notifications connected' : 'Live reconnecting — polling every 30s'}</span>
}
