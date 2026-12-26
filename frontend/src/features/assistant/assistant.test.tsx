import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw'
import { setupServer } from 'msw/node'
import { MemoryRouter } from 'react-router'
import { afterAll, afterEach, beforeAll, beforeEach, expect, test } from 'vitest'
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
afterEach(() => server.resetHandlers())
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
  render(<MemoryRouter><AssistantPage /></MemoryRouter>)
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
