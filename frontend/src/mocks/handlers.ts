import { delay, http, HttpResponse } from 'msw'
import type { PlanRequest } from '../shared/api/client'
import { fares, lines, stations } from './network'
import { nearby, plan, search } from './planner'

const empty = { text: null, route: null, places: [], stations: [] }

const fail = (code: string, status: number) => HttpResponse.json({ code }, { status })

export const handlers = [
  http.get('*/api/v1/lines', () => HttpResponse.json(lines)),
  http.get('*/api/v1/fares', () => HttpResponse.json(fares)),
  http.get('*/api/v1/stations', ({ request }) =>
    HttpResponse.json(search(new URL(request.url).searchParams.get('q') ?? '')),
  ),
  http.get('*/api/v1/stations/:id', ({ params }) => {
    const s = stations.get(String(params.id))
    return s ? HttpResponse.json(s) : fail('NOT_FOUND', 404)
  }),
  http.post('*/api/v1/stations/nearby', async ({ request }) => {
    const b = (await request.json()) as { lat: number; lon: number; limit: number }
    await delay(250)
    return HttpResponse.json(nearby(b.lat, b.lon, b.limit))
  }),
  http.post('*/api/v1/routes/plan', async ({ request }) => {
    const b = (await request.json()) as PlanRequest
    await delay(350)
    if (b.originStationId === b.destinationStationId) return fail('SAME_ORIGIN_AND_DESTINATION', 400)
    const route = plan(b.originStationId, b.destinationStationId, b.optimization)
    return route ? HttpResponse.json(route) : fail('NO_ROUTE', 404)
  }),
  // Without a backend the assistant knows one trip and one place, enough to review the page.
  http.post('*/api/v1/assistant/ask', async ({ request }) => {
    const { question } = (await request.json()) as { question: string }
    await delay(350)
    if (/abbassia|العباسية/i.test(question))
      return HttpResponse.json({ ...empty, kind: 'ROUTE', route: plan('SADAT', 'ABBASSIA', 'FEWEST_TRANSFERS') })
    if (/church|كنائس/i.test(question))
      return HttpResponse.json({
        ...empty,
        kind: 'ANSWER',
        text: /church/i.test(question) ? 'You can visit the Hanging Church. Use Mar Girgis station.' : 'يمكنك زيارة الكنيسة المعلقة. انزل في محطة مار جرجس.',
        places: [
          {
            id: 'HANGING_CHURCH',
            nameEn: 'Hanging Church',
            nameAr: 'الكنيسة المعلقة',
            visitorStatus: null,
            statusCheckedOn: null,
            station: { id: 'MAR_GIRGIS', nameEn: 'Mar Girgis', nameAr: 'مار جرجس' },
            straightLineM: 110,
            sources: [{ title: 'Hanging Church, Wikipedia', url: 'https://en.wikipedia.org/wiki/Hanging_Church' }],
          },
        ],
        stations: [stations.get('MAADI')],
      })
    return HttpResponse.json({ ...empty, kind: 'UNKNOWN' })
  }),
]
