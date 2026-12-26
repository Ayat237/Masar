import { z } from 'zod'
import { AssistantReply, FareTable, LineDetail, NearbyStation, RoutePlan, Station, type Preference } from './schemas'

const BASE = import.meta.env.VITE_API_URL ?? '/api/v1'

export class ApiError extends Error {
  code: string
  constructor(code: string) {
    super(code)
    this.code = code
  }
}

async function request<T extends z.ZodType>(schema: T, path: string, init?: RequestInit): Promise<z.infer<T>> {
  let res: Response
  try {
    res = await fetch(BASE + path, { ...init, headers: { 'Content-Type': 'application/json' } })
  } catch (e) {
    if (init?.signal?.aborted) throw e
    throw new ApiError('NETWORK')
  }
  const body: unknown = await res.json().catch(() => null)
  if (!res.ok) {
    const parsed = z.object({ code: z.string() }).safeParse(body)
    throw new ApiError(parsed.success ? parsed.data.code : 'SERVER')
  }
  return schema.parse(body)
}

export type PlanRequest = {
  originStationId: string
  destinationStationId: string
  optimization: Preference
}

/** Where the last question wanted to go, sent when the assistant asked where the trip starts. */
export type GoingTo = { stationId: string; placeId?: string }

export const api = {
  stations: (q = '', signal?: AbortSignal) =>
    request(z.array(Station), `/stations?q=${encodeURIComponent(q)}`, { signal }),
  station: (id: string) => request(Station, `/stations/${encodeURIComponent(id)}`),
  lines: () => request(z.array(LineDetail), '/lines'),
  fares: () => request(z.array(FareTable), '/fares'),
  // POST keeps coordinates out of URLs and access logs.
  nearby: (lat: number, lon: number) =>
    request(z.array(NearbyStation), '/stations/nearby', {
      method: 'POST',
      body: JSON.stringify({ lat, lon, limit: 3 }),
    }),
  plan: (body: PlanRequest) => request(RoutePlan, '/routes/plan', { method: 'POST', body: JSON.stringify(body) }),
  ask: (question: string, goingTo?: GoingTo) =>
    request(AssistantReply, '/assistant/ask', { method: 'POST', body: JSON.stringify({ question, goingTo }) }),
}
