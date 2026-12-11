import { useMutation, useQueryClient } from '@tanstack/react-query'
import { addPet, deletePet, updatePet } from '../../api/pets'
import type { PetFields } from '../../api/types'

// A pet change affects what other screens show: the owner's details (which hold the pet), the owner lists (they show
// each owner's pets) and the pet type counts. Nothing else is invalidated, so other owners' details stay cached.

export function useAddPet(ownerId: number) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (fields: PetFields) => addPet(ownerId, fields),
    onSuccess: () =>
      Promise.all([
        queryClient.invalidateQueries({ queryKey: ['owner', ownerId] }),
        queryClient.invalidateQueries({ queryKey: ['owners'] }),
        queryClient.invalidateQueries({ queryKey: ['pet-types'] }),
      ]),
  })
}

export function useUpdatePet(petId: number, ownerId: number) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (fields: PetFields) => updatePet(petId, fields),
    onSuccess: () =>
      Promise.all([
        queryClient.invalidateQueries({ queryKey: ['owner', ownerId] }),
        queryClient.invalidateQueries({ queryKey: ['owners'] }),
        queryClient.invalidateQueries({ queryKey: ['pet-types'] }),
      ]),
  })
}

export function useDeletePet(petId: number, ownerId: number) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: () => deletePet(petId),
    onSuccess: () =>
      Promise.all([
        queryClient.invalidateQueries({ queryKey: ['owner', ownerId] }),
        queryClient.invalidateQueries({ queryKey: ['owners'] }),
        queryClient.invalidateQueries({ queryKey: ['pet-types'] }),
      ]),
  })
}
