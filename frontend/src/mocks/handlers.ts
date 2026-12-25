import { delay, http, HttpResponse } from 'msw'
import type { PlanRequest } from '../shared/api/client'
import { fares, lines, stations } from './network'
import { nearby, plan, search } from './planner'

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
]
