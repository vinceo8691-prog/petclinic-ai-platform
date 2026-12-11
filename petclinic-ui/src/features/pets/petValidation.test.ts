import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { validatePetField } from './petValidation'

const DATE_RULE = 'Date of Birth must be a date no older than 50 years ago and not in the future.'

describe('validatePetField: birthDate', () => {
  beforeEach(() => {
    // Just after local midnight on 9 December 2026. In a timezone ahead of UTC it is still the 8th in UTC,
    // which is what used to make "today" look like a future date.
    vi.useFakeTimers({ toFake: ['Date'] })
    vi.setSystemTime(new Date(2026, 11, 9, 0, 30))
  })

  afterEach(() => {
    vi.useRealTimers()
  })

  it('accepts today, judged by the local calendar day', () => {
    expect(validatePetField('birthDate', '2026-12-09')).toBeUndefined()
  })

  it('rejects tomorrow', () => {
    expect(validatePetField('birthDate', '2026-12-10')).toBe(DATE_RULE)
  })

  it('accepts exactly 50 years ago and rejects the day before', () => {
    expect(validatePetField('birthDate', '1976-12-09')).toBeUndefined()
    expect(validatePetField('birthDate', '1976-12-08')).toBe(DATE_RULE)
  })

  it('requires a value', () => {
    expect(validatePetField('birthDate', '')).toBe('Date of Birth is required.')
  })

  it('returns the rule message, and does not throw, for text that is not a date', () => {
    expect(validatePetField('birthDate', 'not a date')).toBe(DATE_RULE)
    expect(validatePetField('birthDate', '2021-02-31')).toBe(DATE_RULE)
  })
})
