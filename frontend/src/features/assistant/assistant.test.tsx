import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw'
import { setupServer } from 'msw/node'
import { MemoryRouter } from 'react-router'
import { afterAll, afterEach, beforeAll, beforeEach, expect, test, vi } from 'vitest'
import { handlers } from '../../mocks/handlers'
import { stations } from '../../mocks/network'
import i18n from '../../shared/i18n'
import AssistantPage from './AssistantPage'

const server = setupServer(...handlers)
beforeAll(() => {
  Element.prototype.scrollIntoView = () => {}
  server.listen({ onUnhandledFrame: 'error' })
})
beforeEach(async () => void (await i18n.changeLanguage('en')))
afterEach(() => {
  server.resetHandlers()
  vi.unstubAllGlobals()
})
afterAll(() => server.close())

const reply = (body: object) =>
  server.use(
    http.post('*/assistant/ask', () => HttpResponse.json({ text: null, route: null, places: [], stations: [], ...body })),
  )
const failWith = (code: string, status: number) =>
  server.use(http.post('*/assistant/ask', () => HttpResponse.json({ code }, { status }), { once: true }))
const garden = {
  id: 'ORMAN_GARDEN',
  nameEn: 'Orman Garden',
  nameAr: 'حديقة الأورمان',
  visitorStatus: 'CLOSED',
  statusCheckedOn: '2026-12-26',
  station: { id: 'DOKKI', nameEn: 'Dokki', nameAr: 'الدقي' },
  straightLineM: 1118,
  sources: [{ title: 'Visitor page', url: 'https://gizazoo.com/visit' }],
}

async function ask(question: string) {
  const user = userEvent.setup()
  render(
    <QueryClientProvider client={new QueryClient()}>
      <MemoryRouter><AssistantPage /></MemoryRouter>
    </QueryClientProvider>,
  )
  await user.type(screen.getByRole('textbox'), question + '{Enter}')
  return user
}

test('a trip question shows the route card and its ticket', async () => {
  await ask('How do I get from Sadat to Abbassia?')
  const open = await screen.findByRole('link', { name: 'Open in planner' })
  expect(open).toHaveAttribute('href', '/?from=SADAT&to=ABBASSIA&opt=FEWEST_TRANSFERS')
  expect(screen.getAllByText('10 EGP').length).toBeGreaterThan(0)
})

test('an answer shows its places, the closed warning and the sources', async () => {
  reply({ kind: 'ANSWER', text: 'Orman Garden was closed.', places: [garden] })
  await ask('a garden with roses')
  expect(await screen.findByText('Orman Garden was closed.')).toBeInTheDocument()
  expect(screen.getByText('Closed when we checked on 26 Dec 2026')).toBeInTheDocument()
  expect(screen.getByRole('link', { name: 'Dokki station, 1.1 km in a straight line' })).toHaveAttribute('href', '/stations/DOKKI')
  expect(screen.getByText('Visitor page')).toHaveAttribute('href', 'https://gizazoo.com/visit')
})

test('text from the AI is never read as HTML', async () => {
  reply({ kind: 'ANSWER', text: '<img src=x onerror=alert(1)>' })
  await ask('hello')
  expect(await screen.findByText('<img src=x onerror=alert(1)>')).toBeInTheDocument()
  expect(document.querySelector('img')).toBeNull()
})

test('a trip without a start asks for it', async () => {
  reply({ kind: 'ASK_ORIGIN', stations: [stations.get('ABBASSIA')] })
  await ask('How do I get to Abbassia?')
  expect(await screen.findByText(/Where does your trip to Abbassia start/)).toBeInTheDocument()
  expect(screen.getByRole('link', { name: 'Open in planner' })).toHaveAttribute('href', '/?to=ABBASSIA')
})

const locationIs = (answer: { lat: number; lon: number } | 'denied') =>
  vi.stubGlobal('navigator', {
    ...navigator,
    geolocation: {
      getCurrentPosition: (ok: PositionCallback, no: PositionErrorCallback) =>
        answer === 'denied'
          ? no({ code: 1, PERMISSION_DENIED: 1 } as GeolocationPositionError)
          : ok({ coords: { latitude: answer.lat, longitude: answer.lon } } as GeolocationPosition),
    },
  })

test('the location button starts the trip at the closest station', async () => {
  const maadi = stations.get('MAADI')!
  locationIs(maadi)
  const user = await ask('How do I get to Dokki?')
  await user.click(await screen.findByRole('button', { name: 'Use my location' }))
  expect(await screen.findByText('Get off here')).toBeInTheDocument()
  expect(screen.getByRole('link', { name: 'Open in planner' })).toHaveAttribute('href', '/?from=MAADI&to=DOKKI&opt=FEWEST_TRANSFERS')
  expect(screen.getByText('I am near Maadi station')).toBeInTheDocument()
  expect(screen.getByText(/The closest station to you is Maadi, 0 m/)).toBeInTheDocument()
  expect(screen.queryByRole('button', { name: 'Use my location' })).toBeNull()
})

test('someone already at the destination station gets no trip', async () => {
  locationIs(stations.get('DOKKI')!)
  const user = await ask('How do I get to Dokki?')
  await user.click(await screen.findByRole('button', { name: 'Use my location' }))
  expect(await screen.findByText(/That is already the station for this trip/)).toBeInTheDocument()
})

test('without location access the station can be written instead', async () => {
  locationIs('denied')
  const user = await ask('How do I get to Dokki?')
  await user.click(await screen.findByRole('button', { name: 'Use my location' }))
  expect(await screen.findByText(/Location access is off/)).toBeInTheDocument()
  await user.type(screen.getByRole('textbox'), 'Maadi{Enter}')
  expect(await screen.findByText('Get off here')).toBeInTheDocument()
  expect(screen.getByRole('link', { name: 'Open in planner' })).toHaveAttribute('href', '/?from=MAADI&to=DOKKI&opt=FEWEST_TRANSFERS')
})

const museum = (id: string, nameEn: string, nameAr: string) => ({ ...garden, id, nameEn, nameAr, visitorStatus: null, statusCheckedOn: null })
const museums = [museum('COPTIC_MUSEUM', 'Coptic Museum', 'المتحف القبطي'), museum('EGYPTIAN_MUSEUM', 'Egyptian Museum', 'المتحف المصري')]
/** Replies in order, and keeps what the page sent. */
const conversation = (...replies: object[]) => {
  const sent: object[] = []
  server.use(
    http.post('*/assistant/ask', async ({ request }) => {
      sent.push((await request.json()) as object)
      return HttpResponse.json({ text: null, route: null, places: [], stations: [], ...replies[sent.length - 1] })
    }),
  )
  return sent
}

test('an unclear place can be chosen with a button', async () => {
  const sent = conversation({ kind: 'ASK_WHICH', places: museums }, { kind: 'ANSWER', text: 'Use Mar Girgis station.' })
  const user = await ask('nearest station to the museum')
  expect(await screen.findByText(/Which place do you mean/)).toBeInTheDocument()
  await user.click(screen.getByRole('button', { name: 'Coptic Museum' }))
  expect(await screen.findByText('Use Mar Girgis station.')).toBeInTheDocument()
  expect(sent[1]).toEqual({ question: 'Coptic Museum', unclearQuestion: 'nearest station to the museum' })
  expect(screen.queryByRole('button', { name: 'Egyptian Museum' })).toBeNull()
})

test('an unclear start keeps the destination of the trip', async () => {
  const sent = conversation(
    { kind: 'ASK_ORIGIN', stations: [stations.get('DOKKI')] },
    { kind: 'ASK_WHICH', places: museums },
    { kind: 'ANSWER', text: 'Here is your trip.' },
  )
  const user = await ask('How do I get to Dokki?')
  await screen.findByText(/Where does your trip to Dokki start/)
  await user.type(screen.getByRole('textbox'), "I'm at the museum{Enter}")
  await user.click(await screen.findByRole('button', { name: 'Egyptian Museum' }))
  expect(await screen.findByText('Here is your trip.')).toBeInTheDocument()
  expect(sent[2]).toEqual({ question: 'Egyptian Museum', goingTo: { stationId: 'DOKKI' }, unclearQuestion: "I'm at the museum" })
})

test('the daily limit has its own message and the page keeps working', async () => {
  failWith('AI_DAILY_LIMIT', 429)
  await ask('old churches')
  expect(await screen.findByText('Daily AI limit reached')).toBeInTheDocument()
  expect(screen.getByRole('textbox')).toBeEnabled()
})

test('a busy assistant can be asked again', async () => {
  failWith('AI_BUSY', 503)
  const user = await ask('old churches')
  expect(await screen.findByText(/The assistant is busy/)).toBeInTheDocument()
  await user.click(screen.getByRole('button', { name: 'Try again' }))
  expect(await screen.findByText(/You can visit the Hanging Church/)).toBeInTheDocument()
  expect(screen.queryByText(/The assistant is busy/)).toBeNull()
})

test('works in Arabic', async () => {
  await i18n.changeLanguage('ar')
  await ask('ما الكنائس القديمة؟')
  expect(await screen.findByText(/يمكنك زيارة الكنيسة المعلقة/)).toBeInTheDocument()
  expect(screen.getByRole('link', { name: 'محطة مار جرجس، 110 م بخط مستقيم' })).toBeInTheDocument()
})
