import { useEffect, useRef, useState, useMemo, type SubmitEvent } from 'react'
import { Link } from 'react-router-dom'
import type { PetFields, PetTypeWithCounts } from '../../api/types'
import { Button, buttonClassName } from '../../components/Button'
import { TextField } from '../../components/TextField'
import { SelectField } from '../../components/SelectField'
import {
  FIELD_LABELS,
  PET_FIELD_ORDER,
  PetFormValues,
  validatePet,
  type PetField,
  type ServerPetErrors,
} from './petValidation'
import styles from './PetForm.module.css'

interface Props {
  initialValues: PetFormValues
  petTypes: PetTypeWithCounts[]
  petTypesLoading: boolean
  /** True when the list failed to load; Save stays disabled. */
  petTypesUnavailable: boolean
  submitLabel: string
  pendingLabel: string
  isPending: boolean
  /** Where Cancel goes. */
  cancelTo: string
  /** Called with trimmed values once they pass validation. */
  onSubmit: (fields: PetFields) => void
  /**
   * Fields the server rejected in the last save. Each shows under its field, and in the summary, only
   * while the field still holds the value that was rejected.
   */
  serverErrors?: ServerPetErrors
}

const NO_SERVER_ERRORS: ServerPetErrors = {}

/** The pet form shared by Add pet and Edit pet. The server stays authoritative on validation. */
export function PetForm({
  initialValues,
  petTypes,
  petTypesLoading,
  petTypesUnavailable,
  submitLabel,
  pendingLabel,
  isPending,
  cancelTo,
  onSubmit,
  serverErrors = NO_SERVER_ERRORS,
}: Props) {
  const [values, setValues] = useState<PetFormValues>(initialValues)
  const [failedSubmits, setFailedSubmits] = useState(0)
  const summary = useRef<HTMLDivElement>(null)

  const allErrors = validatePet(values)
  // The server's complaint about a field goes away as soon as the user changes that field.
  const sortedTypes = useMemo(
    () => [...petTypes].sort((first, second) => first.name.localeCompare(second.name)),
    [petTypes],
  )
  const canSave = !isPending && !petTypesLoading && !petTypesUnavailable && sortedTypes.length > 0

  const serverMessage = (field: PetField) => {
    const rejected = serverErrors[field]
    return rejected && values[field] === rejected.rejectedValue ? rejected.message : undefined
  }

  // Errors appear after the first submit attempt, then update as the user fixes each field.
  const visible = (field: PetField) => (failedSubmits > 0 ? allErrors[field] : undefined) ?? serverMessage(field)
  const summaryFields = PET_FIELD_ORDER.filter((field) => visible(field))
  const hasServerMessages = summaryFields.some((field) => serverMessage(field))

  useEffect(() => {
    if (failedSubmits > 0) summary.current?.focus()
  }, [failedSubmits])

  useEffect(() => {
    if (Object.keys(serverErrors).length > 0) summary.current?.focus()
  }, [serverErrors])

  function handleSubmit(event: SubmitEvent) {
    event.preventDefault()
    if (Object.keys(allErrors).length > 0) {
      setFailedSubmits((count) => count + 1)
      return
    }
    const chosen = petTypes.find((petType) => String(petType.id) === values.typeId)
    if (!chosen) return // cannot happen once validation passes, but keeps the type safe
    onSubmit({
      name: values.name.trim(),
      birthDate: values.birthDate,
      type: { id: chosen.id, name: chosen.name },
    })
  }

  function focusField(field: PetField) {
    document.getElementById(`pet-${field}`)?.focus()
  }

  function setField(field: PetField, value: string) {
    setValues((current) => ({ ...current, [field]: value }))
  }

  return (
    <div className={styles.formPanel}>
      <form className={styles.form} onSubmit={handleSubmit} noValidate>
        <p className={styles.note}>All fields are required.</p>

        {summaryFields.length > 0 && (
          <div ref={summary} tabIndex={-1} role="alert" className={styles.summary}>
            <strong>
              {hasServerMessages
                ? 'Some fields were not accepted. Please fix them below.'
                : 'Please fix the following:'}
            </strong>
            <ul>
              {summaryFields.map((summaryField) => (
                <li key={summaryField}>
                  <a
                    href={`#pet-${summaryField}`}
                    onClick={(event) => {
                      event.preventDefault()
                      focusField(summaryField)
                    }}
                  >
                    {FIELD_LABELS[summaryField]}
                  </a>
                  : {visible(summaryField)}
                </li>
              ))}
            </ul>
          </div>
        )}

        <div className={styles.row}>
          <TextField
            id="pet-name"
            label="Name"
            value={values.name}
            error={visible('name')}
            autoComplete="off"
            onChange={(event) => setField('name', event.target.value)}
          />
        </div>

        <TextField
          id="pet-birthDate"
          label="Date of Birth"
          type="date"
          value={values.birthDate}
          onChange={(event) => setField('birthDate', event.target.value)}
          error={visible('birthDate')}
        />

        <SelectField
          id="pet-typeId"
          label="Type"
          required
          value={values.typeId}
          error={visible('typeId')}
          onChange={(event) => setField('typeId', event.target.value)}
        >
          <option value="">{petTypesLoading ? 'Loading types…' : 'Select a type'}</option>
          {sortedTypes.map((petType) => (
            <option key={petType.id} value={String(petType.id)}>
              {petType.name}
            </option>
          ))}
        </SelectField>

        <div className={styles.buttons}>
          <Button type="submit" variant="primary" disabled={!canSave}>
            {isPending ? pendingLabel : submitLabel}
          </Button>
          <Link to={cancelTo} className={buttonClassName('secondary')}>
            Cancel
          </Link>
        </div>
      </form>
    </div>
  )
}
