import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http } from 'msw'
import { setupServer } from 'msw/node'
import { MemoryRouter, Route, Routes } from 'react-router'
import { afterAll, afterEach, beforeAll, beforeEach, expect, test, vi } from 'vitest'
import { handlers } from '../../mocks/handlers'
import i18n from '../../shared/i18n'
import { PlannerPage } from './PlannerPage'
import { FareTicket } from './FareTicket'

vi.mock('../map/NetworkMap', () => ({ default: () => null }))
const server = setupServer(...handlers)
let plans = 0
beforeAll(() => {
  window.matchMedia = (() => ({ matches: false, addEventListener() {}, removeEventListener() {} })) as never
  window.scrollTo = () => {}
  server.listen({ onUnhandledFrame: 'error' })
})
beforeEach(async () => {
  plans = 0
  server.use(http.post('*/routes/plan', () => void plans++))
  await i18n.changeLanguage('en')
})
afterEach(() => server.resetHandlers())
afterAll(() => server.close())

const show = (url = '/') =>
  render(
    <QueryClientProvider client={new QueryClient()}>
      <MemoryRouter initialEntries={[url]}><PlannerPage /></MemoryRouter>
    </QueryClientProvider>,
  )

test('plans a trip with the keyboard and records exactly one search', async () => {
  const user = userEvent.setup()
  show()
  await user.click(await screen.findByRole('combobox', { name: 'From' }))
  await user.keyboard('sadat')
  await screen.findByRole('option', { name: /Sadat/ })
  await vi.waitFor(async () => {
    await user.keyboard('{Enter}')
    expect(screen.getByRole('combobox', { name: 'From' })).toHaveValue('Sadat')
  })
  await user.click(screen.getByRole('combobox', { name: 'To' }))
  await user.keyboard('abbassia')
  await user.click(await screen.findByRole('option', { name: /Abbassia/ }))
  expect(plans).toBe(0)
  await user.click(screen.getByRole('button', { name: 'Find route' }))
  expect(await screen.findByRole('heading', { name: 'Sadat to Abbassia' })).toBeInTheDocument()
  expect(await screen.findByText('Time not available')).toBeInTheDocument()
  expect(screen.getAllByText('10 EGP').length).toBeGreaterThan(0)
  expect(plans).toBe(1)
})

test('Back returns to the screen before the trip', async () => {
  const user = userEvent.setup()
  render(
    <QueryClientProvider client={new QueryClient()}>
      <MemoryRouter initialEntries={['/stations', '/?from=SADAT&to=DOKKI&opt=FEWEST_STOPS&go=1']} initialIndex={1}>
        <Routes>
          <Route path="/" element={<PlannerPage />} />
          <Route path="/stations" element={<p>Station list</p>} />
        </Routes>
      </MemoryRouter>
    </QueryClientProvider>,
  )
  await user.click(await screen.findByRole('button', { name: 'Back' }))
  expect(await screen.findByText('Station list')).toBeInTheDocument()
})

test('Back on a trip opened from a link shows its form with both stations', async () => {
  const user = userEvent.setup()
  show('/?from=SADAT&to=DOKKI&opt=FEWEST_STOPS&go=1')
  await user.click(await screen.findByRole('button', { name: 'Back' }))
  expect(await screen.findByRole('combobox', { name: 'From' })).toHaveValue('Sadat')
  expect(screen.getByRole('combobox', { name: 'To' })).toHaveValue('Dokki')
  expect(screen.queryByRole('button', { name: 'Back' })).toBeNull()
})

test('blocks an incomplete form', async () => {
  const user = userEvent.setup()
  show()
  const submit = screen.getByRole('button', { name: 'Find route' })
  await vi.waitFor(() => expect(submit).toBeEnabled())
  await user.click(submit)
  expect(screen.getAllByText('Choose a station from the list.')).toHaveLength(2)
  expect(plans).toBe(0)
})

test('shows an Arabic trip', async () => {
  await i18n.changeLanguage('ar')
  show('/?from=SADAT&to=DOKKI&opt=FEWEST_STOPS&go=1')
  expect(await screen.findByText('محطتان')).toBeInTheDocument()
  expect(document.documentElement.dir).toBe('rtl')
})

test('an unknown price is never shown as zero', () => {
  render(<FareTicket fare={{ currency: 'EGP', total: null, legs: [{ mode: 'METRO', stationsCounted: 3, price: null }] }} />)
  expect(screen.getAllByText('Price not available')).toHaveLength(2)
  expect(screen.queryByText(/0 EGP/)).toBeNull()
})
