import { request } from './client'
import type { PetTypeWithCounts } from './types'

export function listPetTypes(signal?: AbortSignal): Promise<PetTypeWithCounts[]> {
  return request<PetTypeWithCounts[]>('/pettypes', { signal })
}
