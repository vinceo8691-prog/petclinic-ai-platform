import { useMemo } from 'react'
import { useNavigate } from 'react-router-dom'
import { describeError, isAccessError, describeWriteError } from '../../api/client'
import type { Owner } from '../../api/types'
import { BackLink } from '../../components/BackLink'
import { ErrorAlert } from '../../components/ErrorAlert'
import { PageHeader } from '../../components/PageHeader'
import { useDocumentTitle } from '../../lib/useDocumentTitle'
import { PetForm } from './PetForm'
import { petErrorsFromServer, PetFormValues } from './petValidation'
import { useAddPet } from './usePets'
import { useOwnerFromRoute, OwnerNotFound } from '../owners/OwnerRoute'
import { OwnerLoadStatus } from '../owners/OwnerRoute'
import { usePetTypes } from '../pettypes/usePetTypes'

const EMPTY: PetFormValues = { name: '', birthDate: '', typeId: '' }

export function AddPetPage() {
  const { owner, notFound, loadState } = useOwnerFromRoute()
  // Set here, not in AddPet: a child's effect runs before its parent's, so the parent's title would win.
  useDocumentTitle('Add pet')

  if (notFound) return <OwnerNotFound />

  return (
    <>
      <BackLink to="/owners">Owners</BackLink>
      <OwnerLoadStatus {...loadState} />
      {owner && <AddPet owner={owner} />}
    </>
  )
}

function AddPet({ owner }: { owner: Owner }) {
  const navigate = useNavigate()
  const addPet = useAddPet(owner.id)
  const serverErrors = useMemo(() => petErrorsFromServer(addPet.error), [addPet.error])
  const hasFieldErrors = Object.keys(serverErrors).length > 0
  const petTypes = usePetTypes()
  const detailsPath = `/owners/${owner.id}`

  return (
    <>
      <BackLink to={`/owners/${owner.id}`}>{[owner.firstName, owner.lastName].join(' ')}</BackLink>
      <PageHeader icon="users" title="Add pet" />

      {addPet.error && !hasFieldErrors && (
        <ErrorAlert title="Could not save pet" message={describeWriteError(addPet.error)} />
      )}

      {petTypes.isError && (
        <ErrorAlert
          title="Could not load pet types"
          message={describeError(petTypes.error)}
          onRetry={isAccessError(petTypes.error) ? undefined : () => petTypes.refetch()}
        />
      )}

      <PetForm
        initialValues={EMPTY}
        petTypes={petTypes.data ?? []}
        petTypesLoading={petTypes.isPending}
        petTypesUnavailable={petTypes.isError}
        submitLabel="Save"
        pendingLabel="Saving…"
        isPending={addPet.isPending}
        cancelTo={detailsPath}
        serverErrors={serverErrors}
        onSubmit={(fields) => addPet.mutate(fields, { onSuccess: () => navigate(detailsPath) })}
      />
    </>
  )
}
