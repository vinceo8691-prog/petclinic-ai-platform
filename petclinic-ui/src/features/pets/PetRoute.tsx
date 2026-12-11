import { Link, useParams } from 'react-router-dom'
import { buttonClassName } from '../../components/Button'
import { EmptyState } from '../../components/EmptyState'
import { useDocumentTitle } from '../../lib/useDocumentTitle'
import { Owner } from '../../api/types'
import { parseId, LoadStatusProps } from '../../api/common'
import { usePet } from './usePets'
import { ErrorAlert } from '../../components/ErrorAlert'
import ui from '../../components/ui.module.css'
import { ApiError, describeError, isAccessError } from '../../api/client'

export function PetNotFound({ owner }: { owner: Owner } ) {
  useDocumentTitle('Pet not found')
  return (
    <EmptyState
      title="Pet not found"
      action={
        <Link to={`/owners/${owner.id}`} className={buttonClassName('secondary')}>
          Back to {[owner.firstName, owner.lastName].join(' ')}
        </Link>
      }
    >
      This pet doesn't exist. It may have been deleted.
    </EmptyState>
  )
}

/**
 * Loads the pet named in the URL (/owners/:ownerId/pets/:petId...). Used by the edit page so
 * it handles 404, and loading and errors. Pages render <PetNotFound />
 * when `notFound` is set and <PetLoadStatus {...loadState} /> while there is no pet to show.
 */
export function usePetFromRoute() {
  const petId = parseId(useParams().petId)
  const { data: pet, error, isPending, refetch } = usePet(petId)
  const petNotFound = petId === undefined || (error instanceof ApiError && error.status === 404)

  return {
    pet,
    petId,
    petNotFound,
    loadPetState: { isPending, error, onRetry: () => void refetch() },
  }
}

/** "Loading pet…" or the load error. Renders nothing once the pet is there. */
export function PetLoadStatus({ isPending, error, onRetry }: LoadStatusProps) {
  if (error) {
    const noAccess = isAccessError(error)
    return (
      <ErrorAlert
        title={noAccess ? "You don't have access to this pet" : 'Could not load pet'}
        message={describeError(error)}
        onRetry={noAccess ? undefined : onRetry}
      />
    )
  }
  if (isPending) {
    return (
      <p role="status" className={ui.loading}>
        Loading pet…
      </p>
    )
  }
  return null
}



