import type { ReactNode } from 'react'
import { ProviderDot, SourceBadge, StatusBadge } from '../../components/Badges'
import { Button } from '../../components/Button'
import { Modal } from '../../components/Modal'
import type { AIRequest } from '../../data/types'
import { formatCost, formatDateTime, formatInteger, formatLatency, formatPrice, UNKNOWN } from '../../lib/format'

interface RequestDetailsModalProps {
  request: AIRequest
  onClose: () => void
  onEdit: () => void
}

/** Every stored field of a consumption, including the price snapshot used for its cost. */
export function RequestDetailsModal({ request, onClose, onEdit }: RequestDetailsModalProps) {
  const usage = request.usage
  const pricing = request.pricing
  return (
    <Modal
      open
      size="lg"
      title="Consumption details"
      onClose={onClose}
      footer={
        <>
          <Button variant="ghost" onClick={onClose}>
            Close
          </Button>
          <Button variant="primary" onClick={onEdit}>
            Edit
          </Button>
        </>
      }
    >
      <div className="flex flex-col gap-5 text-sm">
        <Section title="Request">
          <Row label="Date" value={`${formatDateTime(request.occurredAt)} (${request.occurredAt})`} />
          <Row label="Project" value={request.projectName} />
          <Row label="Provider" value={<ProviderDot slug={request.providerSlug} name={request.providerName} />} />
          <Row label="Model" value={`${request.modelName} · ${request.modelIdentifier}`} />
          <Row label="Status" value={<StatusBadge status={request.status} />} />
          <Row label="Source" value={<SourceBadge source={request.source} />} />
          <Row label="Latency" value={formatLatency(request.latencyMs)} />
        </Section>

        <Section title="Tokens">
          {usage ? (
            <>
              <Row label="Input" value={formatInteger(usage.inputTokens)} mono />
              <Row label="Output" value={formatInteger(usage.outputTokens)} mono />
              <Row label="Cache read" value={formatInteger(usage.cacheReadTokens)} mono />
              <Row label="Cache write" value={formatInteger(usage.cacheWriteTokens)} mono />
              <Row label="Total" value={formatInteger(usage.totalTokens)} mono />
            </>
          ) : (
            <p className="text-zinc-500">Token usage unknown for this request.</p>
          )}
        </Section>

        <Section title="Cost">
          <Row label="Estimated cost" value={formatCost(request.costUsd)} mono />
          {pricing ? (
            <>
              <Row label="Input price / 1M" value={formatPrice(pricing.inputPricePerMillion)} mono />
              <Row label="Output price / 1M" value={formatPrice(pricing.outputPricePerMillion)} mono />
              <Row label="Cache read price / 1M" value={formatPrice(pricing.cacheReadPricePerMillion)} mono />
              <Row label="Cache write price / 1M" value={formatPrice(pricing.cacheWritePricePerMillion)} mono />
              <p className="text-xs text-zinc-500">Prices copied when the request was recorded, in USD per million tokens.</p>
            </>
          ) : (
            <p className="text-zinc-500">No pricing was known for this model when the request was recorded.</p>
          )}
        </Section>

        <Section title="Record">
          <Row label="ID" value={request.id} mono />
          <Row label="Created" value={formatDateTime(request.createdAt)} />
          <Row label="Updated" value={formatDateTime(request.updatedAt)} />
          <Row label="Version" value={String(request.version)} mono />
        </Section>
      </div>
    </Modal>
  )
}

function Section({ title, children }: { title: string; children: ReactNode }) {
  return (
    <section>
      <h3 className="mb-2 text-xs font-semibold tracking-wide text-zinc-500 uppercase">{title}</h3>
      <dl className="flex flex-col gap-1.5">{children}</dl>
    </section>
  )
}

function Row({ label, value, mono = false }: { label: string; value: ReactNode; mono?: boolean }) {
  return (
    <div className="flex justify-between gap-4">
      <dt className="text-zinc-500 dark:text-zinc-400">{label}</dt>
      <dd className={`text-right ${mono ? 'font-mono tabular-nums' : ''}`}>{value ?? UNKNOWN}</dd>
    </div>
  )
}
