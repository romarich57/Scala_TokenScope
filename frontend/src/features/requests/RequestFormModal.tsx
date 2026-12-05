import { useState } from 'react'
import { Button } from '../../components/Button'
import { Field, INPUT_CLASS, Select, TextInput } from '../../components/Field'
import { Modal } from '../../components/Modal'
import { InlineError, type Problem } from '../../components/States'
import { ApiError, describeError } from '../../data/apiError'
import { getRequest } from '../../data/requests'
import { REQUEST_STATUSES, WRITABLE_SOURCES, type AIRequest } from '../../data/types'
import { formatSource } from '../../lib/format'
import { useCatalog } from '../filters/useCatalog'
import { emptyForm, formFromRequest, toCreateBody, toUpdateBody, type RequestFormValues } from './requestForm'
import { useRequestMutations } from './useRequestMutations'

interface RequestFormModalProps {
  /** The consumption to edit, or nothing to record a new one. */
  editing?: AIRequest
  onClose: () => void
}

/** Create or edit a consumption. The backend prices it and validates every business rule. */
export function RequestFormModal({ editing, onClose }: RequestFormModalProps) {
  const { projects, providers, models } = useCatalog()
  const { create, update } = useRequestMutations()
  const [current, setCurrent] = useState(editing)
  const [values, setValues] = useState<RequestFormValues>(() => (editing ? formFromRequest(editing) : emptyForm()))
  const [localProblem, setLocalProblem] = useState<Problem | null>(null)
  const [reloading, setReloading] = useState(false)
  const mutation = current ? update : create
  const conflict = mutation.error instanceof ApiError && mutation.error.isVersionConflict

  const set = (key: keyof RequestFormValues) => (value: string) => setValues((v) => ({ ...v, [key]: value }))

  function submit() {
    setLocalProblem(null)
    const showProblem = (message: string) => setLocalProblem({ title: 'Check the form', detail: message, unavailable: false })
    if (current) {
      const parsed = toUpdateBody(values, current.version)
      if (parsed.ok) update.mutate({ id: current.id, body: parsed.value }, { onSuccess: onClose })
      else showProblem(parsed.message)
    } else {
      const parsed = toCreateBody(values)
      if (parsed.ok) create.mutate(parsed.value, { onSuccess: onClose })
      else showProblem(parsed.message)
    }
  }

  /** After a version conflict, loads what is now stored, so the user edits the latest version. */
  async function reloadLatest() {
    if (!current) return
    setReloading(true)
    try {
      const latest = await getRequest(current.id)
      setCurrent(latest)
      setValues(formFromRequest(latest))
      update.reset()
    } catch (error) {
      setLocalProblem(describeError(error))
    } finally {
      setReloading(false)
    }
  }

  return (
    <Modal
      open
      size="lg"
      title={current ? 'Edit consumption' : 'Record a consumption'}
      onClose={onClose}
      footer={
        <>
          <Button variant="ghost" onClick={onClose}>
            Cancel
          </Button>
          <Button variant="primary" onClick={submit} disabled={mutation.isPending || conflict}>
            {mutation.isPending ? 'Saving…' : current ? 'Save changes' : 'Record'}
          </Button>
        </>
      }
    >
      <form
        className="grid gap-4 sm:grid-cols-2"
        onSubmit={(event) => {
          event.preventDefault()
          submit()
        }}
      >
        <div className="flex flex-col gap-2 sm:col-span-2">
          {localProblem && <InlineError problem={localProblem} />}
          {mutation.isError && (
            <InlineError
              problem={describeError(mutation.error)}
              action={
                conflict && (
                  <Button onClick={() => void reloadLatest()} disabled={reloading}>
                    {reloading ? 'Reloading…' : 'Reload latest version'}
                  </Button>
                )
              }
            />
          )}
        </div>

        <Field label="Project">
          <Select
            required
            value={values.projectId}
            placeholder="Choose a project"
            options={projects.map((p) => ({ value: p.id, label: p.name }))}
            onValueChange={set('projectId')}
          />
        </Field>
        <Field label="Model" hint="Priced with the model's current tariff when recorded.">
          <select required value={values.modelId} onChange={(e) => set('modelId')(e.target.value)} className={INPUT_CLASS}>
            <option value="">Choose a model</option>
            {providers.map((provider) => (
              <optgroup key={provider.id} label={provider.name}>
                {models
                  .filter((m) => m.providerId === provider.id)
                  .map((m) => (
                    <option key={m.id} value={m.id}>
                      {m.name}
                      {m.pricing ? '' : ' (pricing unknown)'}
                    </option>
                  ))}
              </optgroup>
            ))}
          </select>
        </Field>
        <Field label="Status">
          <Select
            value={values.status}
            options={REQUEST_STATUSES.map((s) => ({ value: s, label: s === 'SUCCESS' ? 'Success' : 'Error' }))}
            onValueChange={set('status')}
          />
        </Field>
        <Field label="Source" hint={current ? 'The source of a recorded consumption cannot change.' : undefined}>
          <Select
            disabled={!!current}
            value={values.source}
            options={(current ? [current.source] : WRITABLE_SOURCES).map((s) => ({ value: s, label: formatSource(s) }))}
            onValueChange={set('source')}
          />
        </Field>
        <Field label="Date and time" hint="Your local time; stored in UTC.">
          <TextInput type="datetime-local" required value={values.occurredAt} onChange={(e) => set('occurredAt')(e.target.value)} />
        </Field>
        <Field label="Latency (ms)" hint="Leave empty if unknown.">
          <TextInput type="number" min={0} step={1} value={values.latencyMs} onChange={(e) => set('latencyMs')(e.target.value)} />
        </Field>

        <fieldset className="grid gap-4 rounded-md border border-zinc-200 p-3 sm:col-span-2 sm:grid-cols-2 dark:border-zinc-800">
          <legend className="px-1 text-xs text-zinc-500">
            Token usage: input and output together, or all empty when unknown (never zero by default)
          </legend>
          <Field label="Input tokens" hint="Excluding cache reads">
            <TextInput type="number" min={0} step={1} value={values.inputTokens} onChange={(e) => set('inputTokens')(e.target.value)} />
          </Field>
          <Field label="Output tokens">
            <TextInput type="number" min={0} step={1} value={values.outputTokens} onChange={(e) => set('outputTokens')(e.target.value)} />
          </Field>
          <Field label="Cache read tokens" hint="Empty = 0 when input and output are known">
            <TextInput type="number" min={0} step={1} value={values.cacheReadTokens} onChange={(e) => set('cacheReadTokens')(e.target.value)} />
          </Field>
          <Field label="Cache write tokens" hint="Empty = 0 when input and output are known">
            <TextInput type="number" min={0} step={1} value={values.cacheWriteTokens} onChange={(e) => set('cacheWriteTokens')(e.target.value)} />
          </Field>
        </fieldset>
        {/* Lets Enter submit the form from any field. */}
        <button type="submit" hidden />
      </form>
    </Modal>
  )
}
