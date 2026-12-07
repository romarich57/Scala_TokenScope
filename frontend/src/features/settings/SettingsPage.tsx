import { PageHeader } from '../../components/PageHeader'
import { LocalImportPanel } from './LocalImportPanel'
import { TelemetryPanel } from './TelemetryPanel'
import { ModelsPanel } from './ModelsPanel'

/** Providers, models, prices and local session import (PRD §7.7). */
export function SettingsPage() {
  return (
    <>
      <PageHeader title="Settings" description="Catalogue of providers and models, prices, and local session import." />
      <div className="flex flex-col gap-6">
        <ModelsPanel />
        <TelemetryPanel />
        <LocalImportPanel />
      </div>
    </>
  )
}
