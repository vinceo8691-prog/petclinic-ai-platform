import { screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { jsonResponse, makeOwner, makePet, renderApp } from '../../test/utils'

function mockApi(overrides: Record<string, () => Promise<Response>> = {}) {
  const mock = vi.fn<typeof fetch>((input, init) => {
    const url = String(input)
    const override = overrides[`${init?.method ?? 'GET'} ${url}`]
    if (override) return override()
    if (url.endsWith('/owners/1')) return jsonResponse(makeOwner(1))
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

const POST_URL = 'POST /petclinic/api/owners/1/pets'
const created = () => jsonResponse(makePet(4, 'Rex'), 201)

/** Waits for the owner and the pet types, so the form is shown and Save is enabled. Returns the Name field. */
async function findLoadedForm() {
  const name = await screen.findByLabelText('Name')
  await screen.findByRole('option', { name: 'dog' })
  return name
}

function postCall(fetchMock: ReturnType<typeof mockApi>) {
  return fetchMock.mock.calls.find(([, init]) => init?.method === 'POST')
}

describe('AddPetPage', () => {
  it('is reachable from the owner details', async () => {
    mockApi()
    renderApp('/owners/1')

    await userEvent.click(await screen.findByRole('link', { name: 'Add pet' }))

    expect(await screen.findByRole('heading', { name: 'Add pet' })).toBeInTheDocument()
    expect(screen.getByRole('link', { name: /George Franklin/ })).toHaveAttribute('href', '/owners/1')
  })

  it('titles the browser tab "Add pet"', async () => {
    mockApi()
    renderApp('/owners/1/pets/new')

    await findLoadedForm()

    expect(document.title).toBe('Add pet – PetClinic')
  })

  it('starts with an empty form and no type chosen', async () => {
    mockApi()
    renderApp('/owners/1/pets/new')

    expect(await findLoadedForm()).toHaveValue('')
    expect(screen.getByLabelText('Date of Birth')).toHaveValue('')
    expect(screen.getByLabelText('Type')).toHaveValue('')
  })

  it('POSTs the trimmed name and the chosen type, then shows the owner details', async () => {
    const fetchMock = mockApi({ [POST_URL]: created })
    renderApp('/owners/1/pets/new')

    await userEvent.type(await findLoadedForm(), '  Rex ')
    await userEvent.type(screen.getByLabelText('Date of Birth'), '2021-05-01')
    await userEvent.selectOptions(screen.getByLabelText('Type'), 'dog')
    await userEvent.click(screen.getByRole('button', { name: 'Save' }))

    expect(await screen.findByRole('heading', { name: 'George Franklin' })).toBeInTheDocument()
    const post = postCall(fetchMock)!
    expect(post[0]).toBe('/petclinic/api/owners/1/pets')
    expect(JSON.parse(String(post[1]?.body))).toEqual({
      name: 'Rex',
      birthDate: '2021-05-01',
      type: { id: 2, name: 'dog' },
    })
  })

  it('validates before sending anything', async () => {
    const fetchMock = mockApi()
    renderApp('/owners/1/pets/new')

    await findLoadedForm()
    await userEvent.click(screen.getByRole('button', { name: 'Save' }))

    const alert = await screen.findByRole('alert')
    expect(alert).toHaveTextContent('Name is required.')
    expect(alert).toHaveTextContent('Type is required.')
    expect(postCall(fetchMock)).toBeUndefined()
  })

  it('keeps the form and shows the server message when saving fails', async () => {
    mockApi({ [POST_URL]: () => jsonResponse({ detail: 'Could not save the pet' }, 500) })
    renderApp('/owners/1/pets/new')

    await userEvent.type(await findLoadedForm(), 'Rex')
    await userEvent.type(screen.getByLabelText('Date of Birth'), '2021-05-01')
    await userEvent.selectOptions(screen.getByLabelText('Type'), 'dog')
    await userEvent.click(screen.getByRole('button', { name: 'Save' }))

    expect(await screen.findByRole('alert')).toHaveTextContent('Could not save the pet')
    expect(screen.getByLabelText('Name')).toHaveValue('Rex')
  })

  it('says the user may not make the change when the server answers 403', async () => {
    mockApi({ [POST_URL]: () => jsonResponse({ detail: 'Access Denied' }, 403) })
    renderApp('/owners/1/pets/new')

    await userEvent.type(await findLoadedForm(), 'Rex')
    await userEvent.type(screen.getByLabelText('Date of Birth'), '2021-05-01')
    await userEvent.selectOptions(screen.getByLabelText('Type'), 'dog')
    await userEvent.click(screen.getByRole('button', { name: 'Save' }))

    expect(await screen.findByRole('alert')).toHaveTextContent("You don't have permission to make this change.")
  })

  it('explains when the pet types cannot be loaded, and keeps Save disabled', async () => {
    mockApi({ 'GET /petclinic/api/pettypes': () => jsonResponse({ detail: 'boom' }, 500) })
    renderApp('/owners/1/pets/new')

    expect(await screen.findByRole('alert')).toHaveTextContent('Could not load pet types')
    expect(screen.getByRole('button', { name: 'Save' })).toBeDisabled()
  })

  it('cancels back to the owner details without saving', async () => {
    const fetchMock = mockApi()
    renderApp('/owners/1/pets/new')

    await userEvent.click(await screen.findByRole('link', { name: 'Cancel' }))

    expect(await screen.findByRole('heading', { name: 'George Franklin' })).toBeInTheDocument()
    expect(postCall(fetchMock)).toBeUndefined()
  })

  it('shows "not found" for an owner that does not exist', async () => {
    mockApi({ 'GET /petclinic/api/owners/1': () => jsonResponse({ detail: 'Owner not found' }, 404) })
    renderApp('/owners/1/pets/new')

    expect(await screen.findByRole('heading', { name: 'Owner not found' })).toBeInTheDocument()
  })
})
