import { useQuery } from '@tanstack/react-query'
import { listPetTypes } from '../../api/petTypes'

export function usePetTypes() {
  return useQuery({
    queryKey: ['pet-types'],
    queryFn: ({ signal }) => listPetTypes(signal),
  })
}
