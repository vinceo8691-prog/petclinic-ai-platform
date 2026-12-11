import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { renderHook, waitFor } from '@testing-library/react'
import type { ReactNode } from 'react'
import { afterEach } from 'vitest'
import { jsonResponse, makePet } from '../../test/utils'
import { useAddPet, useDeletePet, useUpdatePet } from './usePets'

const OWNER_ID = 1
const PET_ID = 7
const PET_FIELDS = { name: 'Rex', birthDate: '2021-05-01', type: { id: 2, name: 'dog' } }

const OTHER_OWNER_ID = 2
const OWNERS_LIST_KEY = ['owners', { page: 0 }]

/**
 * A client already holding the owner, an owner list, another owner and the pet types, as if their screens had been
 * visited. Nothing observes them, so an invalidation only marks them stale; that mark is what these tests read.
 */
function setUp(response: () => Promise<Response>) {
  vi.stubGlobal('fetch', vi.fn<typeof fetch>(response))
  const client = new QueryClient({ defaultOptions: { queries: { retry: false } } })
  client.setQueryData(['owner', OWNER_ID], { id: OWNER_ID })
  client.setQueryData(['owner', OTHER_OWNER_ID], { id: OTHER_OWNER_ID })
  client.setQueryData(OWNERS_LIST_KEY, { content: [] })
  client.setQueryData(['pet-types'], [{ id: 2, name: 'dog', petCount: 5, visitCount: 6 }])
  const wrapper = ({ children }: { children: ReactNode }) => (
    <QueryClientProvider client={client}>{children}</QueryClientProvider>
  )
  return { client, wrapper }
}

const isStale = (client: QueryClient, queryKey: unknown[]) => client.getQueryState(queryKey)?.isInvalidated

const noContent = () => Promise.resolve(new Response(null, { status: 204 }))

describe('pet mutations refresh what other screens show', () => {
  afterEach(() => {
    vi.unstubAllGlobals()
  })

  it('adding a pet marks the owner, the owner lists and the pet types stale, and no other owner', async () => {
    const { client, wrapper } = setUp(() => jsonResponse(makePet(PET_ID, 'Rex'), 201))
    const { result } = renderHook(() => useAddPet(OWNER_ID), { wrapper })
    expect(isStale(client, ['pet-types'])).toBe(false)

    result.current.mutate(PET_FIELDS)

    await waitFor(() => expect(result.current.isSuccess).toBe(true))
    expect(isStale(client, ['owner', OWNER_ID])).toBe(true)
    expect(isStale(client, OWNERS_LIST_KEY)).toBe(true)
    expect(isStale(client, ['pet-types'])).toBe(true)
    expect(isStale(client, ['owner', OTHER_OWNER_ID])).toBe(false)
  })

  it('updating a pet marks the owner, the owner lists, the pet and the pet types stale', async () => {
    const { client, wrapper } = setUp(noContent)
    client.setQueryData(['pet', PET_ID], makePet(PET_ID, 'Rex'))
    const { result } = renderHook(() => useUpdatePet(PET_ID, OWNER_ID), { wrapper })
    expect(isStale(client, ['pet-types'])).toBe(false)

    result.current.mutate(PET_FIELDS)

    await waitFor(() => expect(result.current.isSuccess).toBe(true))
    expect(isStale(client, ['owner', OWNER_ID])).toBe(true)
    expect(isStale(client, OWNERS_LIST_KEY)).toBe(true)
    expect(isStale(client, ['pet', PET_ID])).toBe(true)
    expect(isStale(client, ['pet-types'])).toBe(true)
  })

  it('deleting a pet drops the pet and marks the owner, the owner lists and the pet types stale', async () => {
    const { client, wrapper } = setUp(noContent)
    client.setQueryData(['pet', PET_ID], makePet(PET_ID, 'Rex'))
    const { result } = renderHook(() => useDeletePet(PET_ID, OWNER_ID), { wrapper })
    expect(isStale(client, ['pet-types'])).toBe(false)

    result.current.mutate()

    await waitFor(() => expect(result.current.isSuccess).toBe(true))
    expect(client.getQueryState(['pet', PET_ID])).toBeUndefined()
    expect(isStale(client, ['owner', OWNER_ID])).toBe(true)
    expect(isStale(client, OWNERS_LIST_KEY)).toBe(true)
    expect(isStale(client, ['pet-types'])).toBe(true)
  })
})
