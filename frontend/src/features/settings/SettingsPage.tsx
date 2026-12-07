import { PageHeader } from '../../components/PageHeader'
import { AccountPanel } from './AccountPanel'
import { LocalImportPanel } from './LocalImportPanel'
import { TelemetryPanel } from './TelemetryPanel'
import { ModelsPanel } from './ModelsPanel'

/** Account, providers, models, prices and local session import (PRD §7.7). */
export function SettingsPage() {
  return (
    <>
      <PageHeader title="Settings" description="Account, catalogue of providers and models, prices, and local session import." />
      <div className="flex flex-col gap-6">
        <AccountPanel />
        <ModelsPanel />
        <TelemetryPanel />
        <LocalImportPanel />
      </div>
    </>
  )
}
