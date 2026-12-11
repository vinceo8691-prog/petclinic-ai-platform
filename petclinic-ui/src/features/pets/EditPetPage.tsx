import { useMemo } from 'react'
import { useNavigate } from 'react-router-dom'
import { describeError, isAccessError, describeWriteError } from '../../api/client'
import type { Owner, Pet } from '../../api/types'
import { BackLink } from '../../components/BackLink'
import { ErrorAlert } from '../../components/ErrorAlert'
import { PageHeader } from '../../components/PageHeader'
import { useDocumentTitle } from '../../lib/useDocumentTitle'
import { PetForm } from './PetForm'
import { petErrorsFromServer, type PetFormValues } from './petValidation'
import { useUpdatePet } from './usePets'
import { useOwnerFromRoute, OwnerNotFound } from '../owners/OwnerRoute'
import { PetNotFound, usePetFromRoute, PetLoadStatus } from './PetRoute'
import { OwnerLoadStatus } from '../owners/OwnerRoute'
import { usePetTypes } from '../pettypes/usePetTypes'

export function EditPetPage() {
  const { owner, notFound, loadState } = useOwnerFromRoute()
  const { pet, petNotFound, loadPetState } = usePetFromRoute()
  // Set here, not in EditPet: a child's effect runs before its parent's, so the parent's title would win.
  // The not-found screens set their own title, which replaces this one.
  useDocumentTitle('Edit pet')

  // A pet that exists but belongs to another owner is treated as not found, so /owners/1/pets/99/edit
  // can never edit (or reveal) a pet of a different owner.
  const petBelongsToOwner = owner && pet ? owner.pets.some((ownedPet) => ownedPet.id === pet.id) : undefined

  if (notFound) return <OwnerNotFound />
  if (owner && (petNotFound || petBelongsToOwner === false)) {
    return <PetNotFound owner={owner} />
  }

  return (
    <>
      <BackLink to="/owners">Owners</BackLink>
      <OwnerLoadStatus {...loadState} />
      <PetLoadStatus {...loadPetState} />
      {owner && pet && petBelongsToOwner && <EditPet owner={owner} pet={pet} />}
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
