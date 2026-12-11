import { screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { jsonResponse, makeOwner, makePet, renderApp, requestedUrls } from '../../test/utils'

// The Edit pet page takes the pet from the owner's list, so the owner holds the pet to edit (Spot, a dog, id 1) and
// no endpoint serves a pet on its own.
const OWNER = makeOwner(1, { pets: [makePet(1, 'Spot', { type: { id: 2, name: 'dog' } }), makePet(2, 'Basil')] })

function mockApi(overrides: Record<string, () => Promise<Response>> = {}) {
  const mock = vi.fn<typeof fetch>((input, init) => {
    const url = String(input)
    const override = overrides[`${init?.method ?? 'GET'} ${url}`]
    if (override) return override()
    if (url.endsWith('/owners/1')) return jsonResponse(OWNER)
    if (url.endsWith('/pettypes'))
      return jsonResponse([
        { id: 1, name: 'cat', petCount: 4, visitCount: 4 },
        { id: 2, name: 'dog', petCount: 5, visitCount: 6 },
      ])
    return jsonResponse({}, 404)
  })
  vi.stubGlobal('fetch', mock)
  return mock
}

const noContent = () => Promise.resolve(new Response(null, { status: 204 }))

/** Waits for the owner and the pet types, so the form is filled in and Save is enabled. Returns the Name field. */
async function findLoadedForm() {
  const name = await screen.findByLabelText('Name')
  await screen.findByRole('option', { name: 'dog' })
  return name
}

function putCall(fetchMock: ReturnType<typeof mockApi>) {
  return fetchMock.mock.calls.find(([, init]) => init?.method === 'PUT')
}

describe('EditPetPage', () => {
  it('prefills the form from the owner, without requesting the pet itself', async () => {
    const fetchMock = mockApi()
    renderApp('/owners/1/pets/1/edit')

    expect(await screen.findByLabelText('Name')).toHaveValue('Spot')
    expect(screen.getByLabelText('Date of Birth')).toHaveValue('2020-09-07')
    expect(screen.getByRole('link', { name: /George Franklin/ })).toHaveAttribute('href', '/owners/1')
    await waitFor(() => expect(screen.getByLabelText('Type')).toHaveValue('2'))
    expect(requestedUrls(fetchMock).filter((url) => url.includes('/pets/'))).toEqual([])
  })

  it('titles the browser tab "Edit pet"', async () => {
    mockApi()
    renderApp('/owners/1/pets/1/edit')

    await findLoadedForm()

    expect(document.title).toBe('Edit pet – PetClinic')
  })

  it('PUTs the trimmed name and the chosen type, then shows the owner details', async () => {
    const fetchMock = mockApi({ 'PUT /petclinic/api/pets/1': noContent })
    renderApp('/owners/1/pets/1/edit')

    const name = await findLoadedForm()
    await userEvent.clear(name)
    await userEvent.type(name, '  Rex ')
    await userEvent.selectOptions(screen.getByLabelText('Type'), 'cat')
    await userEvent.click(screen.getByRole('button', { name: 'Save' }))

    expect(await screen.findByRole('heading', { name: 'George Franklin' })).toBeInTheDocument()
    const put = putCall(fetchMock)!
    expect(put[0]).toBe('/petclinic/api/pets/1')
    expect(JSON.parse(String(put[1]?.body))).toEqual({
      name: 'Rex',
      birthDate: '2020-09-07',
      type: { id: 1, name: 'cat' },
    })
  })

  it('validates before sending anything', async () => {
    const fetchMock = mockApi()
    renderApp('/owners/1/pets/1/edit')

    await userEvent.clear(await findLoadedForm())
    await userEvent.click(screen.getByRole('button', { name: 'Save' }))

    expect(await screen.findByRole('alert')).toHaveTextContent('Name is required.')
    expect(putCall(fetchMock)).toBeUndefined()
  })

  it('keeps the form and shows the server message when saving fails', async () => {
    mockApi({ 'PUT /petclinic/api/pets/1': () => jsonResponse({ detail: 'Could not save the pet' }, 500) })
    renderApp('/owners/1/pets/1/edit')

    await findLoadedForm()
    await userEvent.click(screen.getByRole('button', { name: 'Save' }))

    expect(await screen.findByRole('alert')).toHaveTextContent('Could not save the pet')
    expect(screen.getByLabelText('Name')).toHaveValue('Spot')
  })

  it("shows the server's field message under the field and keeps the entered value", async () => {
    mockApi({
      'PUT /petclinic/api/pets/1': () =>
        jsonResponse(
          {
            status: 400,
            detail: 'The request contains invalid or missing parameters',
            schemaValidationErrors: [
              {
                message: "Field 'name' must not be blank (rejected value: Spot)",
                field: 'name',
                rejectedValue: 'Spot',
                defaultMessage: 'must not be blank',
              },
            ],
          },
          400,
        ),
    })
    renderApp('/owners/1/pets/1/edit')

    await findLoadedForm()
    await userEvent.click(screen.getByRole('button', { name: 'Save' }))

    expect(await screen.findByText('Some fields were not accepted. Please fix them below.')).toBeInTheDocument()
    expect(screen.getByLabelText('Name')).toHaveAccessibleDescription('Name must not be blank.')
    expect(screen.getByLabelText('Name')).toHaveValue('Spot')
  })

  it('says the user may not make the change when the server answers 403', async () => {
    mockApi({ 'PUT /petclinic/api/pets/1': () => jsonResponse({ detail: 'Access Denied' }, 403) })
    renderApp('/owners/1/pets/1/edit')

    await findLoadedForm()
    await userEvent.click(screen.getByRole('button', { name: 'Save' }))

    expect(await screen.findByRole('alert')).toHaveTextContent("You don't have permission to make this change.")
  })

  it('cancels back to the owner details without saving', async () => {
    const fetchMock = mockApi()
    renderApp('/owners/1/pets/1/edit')

    await userEvent.click(await screen.findByRole('link', { name: 'Cancel' }))

    expect(await screen.findByRole('heading', { name: 'George Franklin' })).toBeInTheDocument()
    expect(putCall(fetchMock)).toBeUndefined()
  })

  it('shows "not found" for a pet that is not in the owner\'s list, and never requests it', async () => {
    const fetchMock = mockApi()
    renderApp('/owners/1/pets/99/edit')

    expect(await screen.findByRole('heading', { name: 'Pet not found' })).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Back to George Franklin' })).toHaveAttribute('href', '/owners/1')
    expect(requestedUrls(fetchMock).filter((url) => url.includes('/pets/'))).toEqual([])
  })

  it('shows "not found" when the pet id in the address is not a number', async () => {
    mockApi()
    renderApp('/owners/1/pets/abc/edit')

    expect(await screen.findByRole('heading', { name: 'Pet not found' })).toBeInTheDocument()
  })

  it('shows "not found" for an owner that does not exist', async () => {
    mockApi({ 'GET /petclinic/api/owners/1': () => jsonResponse({ detail: 'Owner not found' }, 404) })
    renderApp('/owners/1/pets/1/edit')

    expect(await screen.findByRole('heading', { name: 'Owner not found' })).toBeInTheDocument()
  })
})
