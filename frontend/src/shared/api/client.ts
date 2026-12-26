import { z } from 'zod'
import {
  AdminLandmark,
  AdminOverview,
  AdminUser,
  AssistantReply,
  AuthResponse,
  FareTable,
  Interchange,
  LineDetail,
  NearbyStation,
  PeakHour,
  RecentSearch,
  RoutePlan,
  SavedRoute,
  Station,
  TopStation,
  TopTrip,
  UserStationUsage,
  type Preference,
} from './schemas'

const BASE = import.meta.env.VITE_API_URL ?? '/api/v1'

export class ApiError extends Error {
  code: string
  constructor(code: string) {
    super(code)
    this.code = code
  }
}

let tokenProvider: () => string | null = () => null
export const setTokenProvider = (fn: () => string | null) => {
  tokenProvider = fn
}

async function request<T extends z.ZodType>(schema: T, path: string, init?: RequestInit): Promise<z.infer<T>> {
  const headers: Record<string, string> = { 'Content-Type': 'application/json' }
  const token = tokenProvider()
  if (token) headers.Authorization = `Bearer ${token}`
  let res: Response
  try {
    res = await fetch(BASE + path, {
      credentials: 'include',
      ...init,
      headers: { ...headers, ...(init?.headers ?? {}) },
    })
  } catch (e) {
    if (init?.signal?.aborted) throw e
    throw new ApiError('NETWORK')
  }
  const body: unknown = res.status === 204 ? null : await res.json().catch(() => null)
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

export type RegisterRequest = {
  name: string
  email: string
  password: string
  language?: string
}
export type LoginRequest = { email: string; password: string }

const Empty = z.unknown().transform(() => null)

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
  /** @param unclearQuestion the last question, when the assistant asked which place it means */
  ask: (question: string, goingTo?: GoingTo, unclearQuestion?: string) =>
    request(AssistantReply, '/assistant/ask', { method: 'POST', body: JSON.stringify({ question, goingTo, unclearQuestion }) }),

  auth: {
    register: (body: RegisterRequest) =>
      request(AuthResponse, '/auth/register', { method: 'POST', body: JSON.stringify(body) }),
    login: (body: LoginRequest) =>
      request(AuthResponse, '/auth/login', { method: 'POST', body: JSON.stringify(body) }),
    refresh: () => request(AuthResponse, '/auth/refresh', { method: 'POST' }),
    logout: () => request(Empty, '/auth/logout', { method: 'POST' }),
  },

  admin: {
    overview: () => request(AdminOverview, '/admin/analytics/overview'),
    topStations: (limit = 10) => request(z.array(TopStation), `/admin/analytics/stations?limit=${limit}`),
    topTrips: (limit = 10) => request(z.array(TopTrip), `/admin/analytics/trips?limit=${limit}`),
    peakHours: () => request(z.array(PeakHour), '/admin/analytics/peak-hours'),
    interchanges: (limit = 10) => request(z.array(Interchange), `/admin/analytics/interchanges?limit=${limit}`),
    landmarks: (limit = 30) => request(z.array(AdminLandmark), `/admin/analytics/landmarks?limit=${limit}`),
    users: (limit = 100) => request(z.array(AdminUser), `/admin/users?limit=${limit}`),
    user: (id: string) => request(AdminUser, `/admin/users/${encodeURIComponent(id)}`),
    userStations: (id: string, limit = 10) =>
      request(z.array(UserStationUsage), `/admin/users/${encodeURIComponent(id)}/stations?limit=${limit}`),
  },

  me: {
    favorites: () => request(z.array(Station), '/me/favorites'),
    addFavorite: (stationId: string) =>
      request(Empty, '/me/favorites', { method: 'POST', body: JSON.stringify({ stationId }) }),
    removeFavorite: (stationId: string) =>
      request(Empty, `/me/favorites/${encodeURIComponent(stationId)}`, { method: 'DELETE' }),
    routes: () => request(z.array(SavedRoute), '/me/routes'),
    saveRoute: (routeId: string, name?: string) =>
      request(Empty, '/me/routes', { method: 'POST', body: JSON.stringify({ routeId, name: name ?? '' }) }),
    removeRoute: (routeId: string) =>
      request(Empty, `/me/routes/${encodeURIComponent(routeId)}`, { method: 'DELETE' }),
    searches: () => request(z.array(RecentSearch), '/me/searches'),
  },
}
