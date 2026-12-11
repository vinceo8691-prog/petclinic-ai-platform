import { serverFieldErrors, type ServerFieldError } from '../../api/client'

// Mirrors the rules in spring-petclinic-rest openapi.yml (PetFields)

export type PetFormErrors = Partial<Record<PetField, string>>

/** What the form holds while editing: the select's value is a string, not a PetType object. */
export interface PetFormValues {
  name: string
  birthDate: string
  typeId: string // "" until a type is chosen
}

export type PetField = keyof PetFormValues

export const PET_FIELD_ORDER: PetField[] = ['name', 'birthDate', 'typeId']

const LABELS: Record<PetField, string> = {
  name: 'Name',
  birthDate: 'Date of Birth',
  typeId: 'Type',
}

const MAX_LENGTH: Record<Exclude<PetField, 'birthDate' | 'typeId'>, number> = {
  name: 30,
}

const NAME_PATTERN = /^\p{L}+([ '-]\p{L}+){0,2}$/u

/** A Date as the user's local calendar day, "YYYY-MM-DD" (not UTC, which can be a different day). */
function toLocalDateString(date: Date): string {
  const month = String(date.getMonth() + 1).padStart(2, '0')
  const day = String(date.getDate()).padStart(2, '0')
  return `${date.getFullYear()}-${month}-${day}`
}

/** True for a real calendar date written as "YYYY-MM-DD" (so not "2021-02-31" or free text). */
function isCalendarDate(dateStr: string): boolean {
  if (!/^\d{4}-\d{2}-\d{2}$/.test(dateStr)) return false
  const [year, month, day] = dateStr.split('-').map(Number)
  const parsed = new Date(Date.UTC(year, month - 1, day))
  return parsed.getUTCFullYear() === year && parsed.getUTCMonth() === month - 1 && parsed.getUTCDate() === day
}

/**
 * Whether the calendar day lies between start and end (both inclusive), judged by local calendar days.
 * Plain "YYYY-MM-DD" strings sort in date order, so they are compared as strings: no timezone is involved.
 * An unparsable value is simply not in range; this never throws, because it also runs on server-sent values.
 */
function isDateBetween(dateStr: string, start: Date, end: Date): boolean {
  if (!isCalendarDate(dateStr)) return false
  return dateStr >= toLocalDateString(start) && dateStr <= toLocalDateString(end)
}

export function validatePetField(field: PetField, rawValue: string): string | undefined {
  const value = rawValue.trim()
  const label = LABELS[field]
  const today = new Date()
  const fiftyYearsAgo = new Date()
  fiftyYearsAgo.setFullYear(today.getFullYear() - 50)

  if (value === '') return `${label} is required.`

  if (field === 'name' && value.length > MAX_LENGTH[field])
    return `${label} must be ${MAX_LENGTH[field]} characters or fewer.`
  if (field === 'name' && !NAME_PATTERN.test(value)) {
    return `${label} can only contain letters, with spaces, hyphens or apostrophes between words.`
  }
  if (field === 'birthDate' && !isDateBetween(value, fiftyYearsAgo, today)) {
    return `${label} must be a date no older than 50 years ago and not in the future.`
  }

  return undefined
}

export function validatePet(values: PetFormValues): PetFormErrors {
  const errors: PetFormErrors = {}
  for (const field of PET_FIELD_ORDER) {
    const message = validatePetField(field, values[field])
    if (message) errors[field] = message
  }
  return errors
}

export const FIELD_LABELS = LABELS

/** A server-rejected pet field: the wording to show, and the value that was rejected. */
export interface RejectedPetField {
  message: string
  rejectedValue: string
}

export type ServerPetErrors = Partial<Record<PetField, RejectedPetField>>

// Plain words and basic punctuation only, so a raw rule such as `must match "^[0-9]{10}$"` is never shown.
const PLAIN_SERVER_MESSAGE = /^[A-Za-z0-9 ,.'-]+$/

function wordServerError(field: PetField, serverError: ServerFieldError): string {
  // The form's own rule says it best. It can only differ from the server's when the two have drifted apart.
  const clientMessage = validatePetField(field, serverError.rejectedValue)
  if (clientMessage) return clientMessage
  if (PLAIN_SERVER_MESSAGE.test(serverError.message)) {
    const sentence = `${LABELS[field]} ${serverError.message}`
    return sentence.endsWith('.') ? sentence : `${sentence}.`
  }
  return `${LABELS[field]} is not valid.`
}

/** The pet fields the server rejected in a failed save, in friendly wording. Unknown fields are left out. */
export function petErrorsFromServer(error: unknown): ServerPetErrors {
  const errors: ServerPetErrors = {}
  for (const serverError of serverFieldErrors(error)) {
    const field = PET_FIELD_ORDER.find((candidate) => candidate === serverError.field)
    if (!field || errors[field]) continue
    errors[field] = { message: wordServerError(field, serverError), rejectedValue: serverError.rejectedValue }
  }
  return errors
}
