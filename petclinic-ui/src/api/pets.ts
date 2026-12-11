import { request } from './client'
import type { Pet, PetFields } from './types'

export function addPet(ownerId: number, fields: PetFields): Promise<Pet> {
  return request<Pet>(`/owners/${ownerId}/pets`, { method: 'POST', body: fields })
}

export function getPet(petId: number, signal?: AbortSignal): Promise<Pet> {
  return request<Pet>(`/pets/${petId}`, { signal })
}

/** The API answers 204 No Content, so callers refetch the pet to see the saved values. */
export function updatePet(petId: number, fields: PetFields): Promise<void> {
  return request<void>(`/pets/${petId}`, { method: 'PUT', body: fields })
}

/** Deletes the pet and, through the API's cascade, their visits. */
export function deletePet(petId: number): Promise<void> {
  return request<void>(`/pets/${petId}`, { method: 'DELETE' })
}
