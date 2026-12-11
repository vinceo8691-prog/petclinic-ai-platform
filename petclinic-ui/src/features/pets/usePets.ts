import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { addPet, deletePet, getPet, updatePet } from '../../api/pets'
import type { PetFields } from '../../api/types'

export function useAddPet(ownerId: number) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (fields: PetFields) => addPet(ownerId, fields),
    onSuccess: () =>
      Promise.all([
        queryClient.invalidateQueries({ queryKey: ['owner', ownerId] }),
        queryClient.invalidateQueries({ queryKey: ['pet-types'] })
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
        queryClient.invalidateQueries({ queryKey: ['pet', petId] }),
        queryClient.invalidateQueries({ queryKey: ['pet-types'] })
      ]),
  })
}

export function usePet(petId: number | undefined) {
  return useQuery({
    queryKey: ['pet', petId],
    queryFn: ({ signal }) => getPet(petId!, signal),
    enabled: petId !== undefined,
  })
}

export function useDeletePet(petId: number, ownerId: number) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: () => deletePet(petId),
    onSuccess: () => {
      // The pet no longer exists, so drop its cached details instead of refetching them.
      queryClient.removeQueries({ queryKey: ['pet', petId] })
      queryClient.invalidateQueries({ queryKey: ['pet-types'] })
      return queryClient.invalidateQueries({ queryKey: ['owner', ownerId] })
    },
  })
}
