import { useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { describeWriteError } from '../../api/client'
import type { Owner, Pet } from '../../api/types'
import { BackLink } from '../../components/BackLink'
import { ConfirmDialog } from '../../components/ConfirmDialog'
import { Icon } from '../../components/Icon'
import { PageHeader } from '../../components/PageHeader'
import { formatDate, formatPhone } from '../../lib/format'
import { useDocumentTitle } from '../../lib/useDocumentTitle'
import { OwnerLoadStatus, OwnerNotFound, useOwnerFromRoute } from './OwnerRoute'
import { useDeleteOwner } from './useOwners'
import { useDeletePet } from '../pets/usePets'
import ui from '../../components/ui.module.css'
import styles from './OwnerDetails.module.css'
import { buttonClassName } from '../../components/Button'

export function OwnerDetailsPage() {
  const { owner, notFound, loadState } = useOwnerFromRoute()
  useDocumentTitle(owner ? `${owner.firstName} ${owner.lastName}` : 'Owner details')

  if (notFound) return <OwnerNotFound />

  return (
    <>
      <BackLink to="/owners">Owners</BackLink>
      <OwnerLoadStatus {...loadState} />
      {owner && <OwnerDetails owner={owner} />}
    </>
  )
}

function OwnerDetails({ owner }: { owner: Owner }) {
  const navigate = useNavigate()
  const deleteOwner = useDeleteOwner(owner.id)
  const [confirmingDelete, setConfirmingDelete] = useState(false)
  const fullName = `${owner.firstName} ${owner.lastName}`

  function confirmDelete() {
    deleteOwner.mutate(undefined, {
      // The owners list shows this message once, taken from the navigation state.
      onSuccess: () => navigate('/owners', { replace: true, state: { notice: `Deleted owner ${fullName}.` } }),
    })
  }

  return (
    <>
      <PageHeader
        icon="users"
        title={fullName}
        actions={
          <>
            <Link to={`/owners/${owner.id}/edit`} className={ui.iconAction} aria-label="Edit owner" title="Edit owner">
              <Icon name="edit" size={18} />
            </Link>
            <button
              type="button"
              className={`${ui.iconAction} ${styles.deleteButton}`}
              aria-label="Delete owner"
              title="Delete owner"
              onClick={() => {
                deleteOwner.reset()
                setConfirmingDelete(true)
              }}
            >
              <Icon name="trash" size={18} />
            </button>
          </>
        }
      />

      <section aria-labelledby="contact-heading" className={styles.section}>
        <h2 id="contact-heading">Contact</h2>
        <dl className={styles.details}>
          <div>
            <dt>Address</dt>
            <dd>{owner.address}</dd>
          </div>
          <div>
            <dt>City</dt>
            <dd>{owner.city}</dd>
          </div>
          <div>
            <dt>Telephone</dt>
            <dd>{formatPhone(owner.telephone)}</dd>
          </div>
        </dl>
      </section>

      <section aria-labelledby="pets-heading" className={styles.section}>
        <PageHeader
          as="h2"
          titleId="pets-heading"
          title={`Pets (${owner.pets.length})`}
          actions={
            <Link to={`/owners/${owner.id}/pets/new`} className={buttonClassName('primary')}>
              <Icon name="plus" />
              Add pet
            </Link>
          }
        />
        {owner.pets.length === 0 ? (
          <p className={styles.none}>This owner has no pets yet.</p>
        ) : (
          <ul className={styles.pets}>
            {owner.pets.map((pet) => (
              <PetCard key={pet.id} ownerId={owner.id} pet={pet} />
            ))}
          </ul>
        )}
      </section>

      {confirmingDelete && (
        <ConfirmDialog
          title={`Delete ${fullName}?`}
          confirmLabel="Delete"
          pendingLabel="Deleting…"
          isPending={deleteOwner.isPending}
          errorMessage={deleteOwner.error ? describeWriteError(deleteOwner.error) : undefined}
          onConfirm={confirmDelete}
          onCancel={() => setConfirmingDelete(false)}
        >
          <p>
            This permanently deletes the owner
            {owner.pets.length > 0 && `, ${petCount(owner.pets.length)} and all of their visits`}. It can't be undone.
          </p>
        </ConfirmDialog>
      )}
    </>
  )
}

function petCount(count: number): string {
  return count === 1 ? '1 pet' : `${count} pets`
}

function visitCount(count: number): string {
  return count === 1 ? '1 visit' : `${count} visits`
}

function PetCard({ ownerId, pet }: { ownerId: number; pet: Pet }) {
  const deletePet = useDeletePet(pet.id, ownerId)
  const [confirmingPetDelete, setConfirmingPetDelete] = useState(false)

  function confirmPetDelete() {
    // No navigation and no callback: useDeletePet refetches the owner, and when that finishes this card
    // (and its dialog) disappears from the list. The dialog shows "Deleting…" until then.
    deletePet.mutate()
  }

  return (
    <li className={styles.pet}>
      <div className={styles.petHeader}>
        <div className={styles.petTitle}>
          <h3>{pet.name}</h3>
          <span className={styles.petType}>{pet.type.name}</span>
        </div>
        <div className={styles.petActions}>
          <Link
            to={`/owners/${ownerId}/pets/${pet.id}/edit`}
            className={ui.iconAction}
            aria-label={`Edit ${pet.name}`}
            title="Edit pet"
          >
            <Icon name="edit" size={18} />
          </Link>
          <button
            type="button"
            className={`${ui.iconAction} ${styles.deleteButton}`}
            aria-label={`Delete ${pet.name}`}
            title="Delete pet"
            onClick={() => {
              deletePet.reset()
              setConfirmingPetDelete(true)
            }}
          >
            <Icon name="trash" size={18} />
          </button>
        </div>
      </div>
      <p className={styles.petMeta}>Born {formatDate(pet.birthDate)}</p>
      {pet.visits.length === 0 ? (
        <p className={styles.none}>No visits recorded.</p>
      ) : (
        <ul className={styles.visits} aria-label={`Visits for ${pet.name}`}>
          {pet.visits.map((visit) => (
            <li key={visit.id}>
              <span className={styles.visitDate}>{formatDate(visit.date ?? '')}</span> {visit.description}
            </li>
          ))}
        </ul>
      )}
      {confirmingPetDelete && (
        <ConfirmDialog
          title={`Delete ${pet.name}?`}
          confirmLabel="Delete"
          pendingLabel="Deleting…"
          isPending={deletePet.isPending}
          errorMessage={deletePet.error ? describeWriteError(deletePet.error) : undefined}
          onConfirm={confirmPetDelete}
          onCancel={() => setConfirmingPetDelete(false)}
        >
          <p>
            This permanently deletes the pet
            {pet.visits.length > 0 && ` and its ${visitCount(pet.visits.length)}`}. It can't be undone.
          </p>
        </ConfirmDialog>
      )}
    </li>
  )
}
