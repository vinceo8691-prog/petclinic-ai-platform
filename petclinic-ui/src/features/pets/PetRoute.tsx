import { Link } from 'react-router-dom'
import { buttonClassName } from '../../components/Button'
import { EmptyState } from '../../components/EmptyState'
import { useDocumentTitle } from '../../lib/useDocumentTitle'
import type { Owner } from '../../api/types'

/** Shown when the pet in the URL is not one of the owner's pets (it never existed, was deleted, or is another owner's). */
export function PetNotFound({ owner }: { owner: Owner }) {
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
