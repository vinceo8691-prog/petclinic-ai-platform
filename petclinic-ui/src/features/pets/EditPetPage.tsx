import { useMemo } from 'react'
import { useNavigate, useParams } from 'react-router-dom'
import { describeError, isAccessError, describeWriteError } from '../../api/client'
import { parseId } from '../../api/common'
import type { Owner, Pet } from '../../api/types'
import { BackLink } from '../../components/BackLink'
import { ErrorAlert } from '../../components/ErrorAlert'
import { PageHeader } from '../../components/PageHeader'
import { useDocumentTitle } from '../../lib/useDocumentTitle'
import { PetForm } from './PetForm'
import { petErrorsFromServer, type PetFormValues } from './petValidation'
import { useUpdatePet } from './usePets'
import { useOwnerFromRoute, OwnerNotFound } from '../owners/OwnerRoute'
import { PetNotFound } from './PetRoute'
import { OwnerLoadStatus } from '../owners/OwnerRoute'
import { usePetTypes } from '../pettypes/usePetTypes'

export function EditPetPage() {
  const { owner, notFound, loadState } = useOwnerFromRoute()
  const petId = parseId(useParams().petId)
  // Set here, not in EditPet: a child's effect runs before its parent's, so the parent's title would win.
  // The not-found screens set their own title, which replaces this one.
  useDocumentTitle('Edit pet')

  if (notFound) return <OwnerNotFound />

  // The pet comes from the owner already loaded (screen-inventory decision A), so there is no request of its own.
  // A pet of another owner, or a petId that is not a number, is not in the list and shows "not found": the page
  // can never request, show or edit a pet of a different owner.
  const pet = owner?.pets.find((ownedPet) => ownedPet.id === petId)
  if (owner && !pet) return <PetNotFound owner={owner} />

  return (
    <>
      <BackLink to="/owners">Owners</BackLink>
      <OwnerLoadStatus {...loadState} />
      {owner && pet && <EditPet owner={owner} pet={pet} />}
    </>
  )
}

function EditPet({ owner, pet }: { owner: Owner; pet: Pet }) {
  const navigate = useNavigate()
  const editPet = useUpdatePet(pet.id, owner.id)
  const serverErrors = useMemo(() => petErrorsFromServer(editPet.error), [editPet.error])
  const hasFieldErrors = Object.keys(serverErrors).length > 0
  const petTypes = usePetTypes()
  const detailsPath = `/owners/${owner.id}`

  const initialValues: PetFormValues = {
    name: pet.name,
    birthDate: pet.birthDate, // already "YYYY-MM-DD", which <input type="date"> expects
    typeId: String(pet.type.id), // the select's value is a string
  }

  return (
    <>
      <BackLink to={detailsPath}>{[owner.firstName, owner.lastName].join(' ')}</BackLink>
      <PageHeader icon="users" title="Edit pet" />

      {editPet.error && !hasFieldErrors && (
        <ErrorAlert title="Could not save pet" message={describeWriteError(editPet.error)} />
      )}

      {petTypes.isError && (
        <ErrorAlert
          title="Could not load pet types"
          message={describeError(petTypes.error)}
          onRetry={isAccessError(petTypes.error) ? undefined : () => petTypes.refetch()}
        />
      )}

      <PetForm
        initialValues={initialValues}
        petTypes={petTypes.data ?? []}
        petTypesLoading={petTypes.isPending}
        petTypesUnavailable={petTypes.isError}
        submitLabel="Save"
        pendingLabel="Saving…"
        isPending={editPet.isPending}
        cancelTo={detailsPath}
        serverErrors={serverErrors}
        onSubmit={(fields) => editPet.mutate(fields, { onSuccess: () => navigate(detailsPath) })}
      />
    </>
  )
}
