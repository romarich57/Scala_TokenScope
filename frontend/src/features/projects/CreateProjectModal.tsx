import { useState } from 'react'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { Button } from '../../components/Button'
import { Field, TextInput } from '../../components/Field'
import { Modal } from '../../components/Modal'
import { InlineError } from '../../components/States'
import { describeError } from '../../data/apiError'
import { createProject } from '../../data/catalog'
import { catalogKeys } from '../filters/useCatalog'
import { invalidateUsage } from '../queryKeys'

/** Creates a project. The backend derives the slug from the name when none is given. */
export function CreateProjectModal({ onClose }: { onClose: () => void }) {
  const client = useQueryClient()
  const [name, setName] = useState('')
  const [slug, setSlug] = useState('')
  const [description, setDescription] = useState('')
  const create = useMutation({
    mutationFn: createProject,
    onSuccess: async () => {
      await Promise.all([client.invalidateQueries({ queryKey: catalogKeys.projects }), invalidateUsage(client)])
      onClose()
    },
  })

  function submit() {
    create.mutate({
      name: name.trim(),
      slug: slug.trim() || undefined,
      description: description.trim() || undefined,
    })
  }

  return (
    <Modal
      open
      title="Create project"
      onClose={onClose}
      footer={
        <>
          <Button variant="ghost" onClick={onClose}>
            Cancel
          </Button>
          <Button variant="primary" onClick={submit} disabled={create.isPending || !name.trim()}>
            {create.isPending ? 'Creating…' : 'Create project'}
          </Button>
        </>
      }
    >
      <form
        className="flex flex-col gap-4"
        onSubmit={(event) => {
          event.preventDefault()
          if (name.trim()) submit()
        }}
      >
        {create.isError && <InlineError problem={describeError(create.error)} />}
        <Field label="Name">
          <TextInput required autoFocus value={name} onChange={(e) => setName(e.target.value)} />
        </Field>
        <Field label="Slug" hint="Optional. Lowercase letters, digits and dashes; derived from the name if empty.">
          <TextInput value={slug} onChange={(e) => setSlug(e.target.value)} placeholder="my-project" />
        </Field>
        <Field label="Description" hint="Optional.">
          <TextInput value={description} onChange={(e) => setDescription(e.target.value)} />
        </Field>
        <button type="submit" hidden />
      </form>
    </Modal>
  )
}
