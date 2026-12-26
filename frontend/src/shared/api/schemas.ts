import { z } from 'zod'

// Working contract until the backend publishes an OpenAPI file.
export const Status = z.enum(['OPEN', 'CLOSED', 'PLANNED', 'UNDER_CONSTRUCTION', 'UNKNOWN'])
export const Mode = z.enum(['METRO', 'MONORAIL'])
export const Preference = z.enum(['FASTEST', 'FEWEST_TRANSFERS', 'FEWEST_STOPS'])

export const LineRef = z.object({
  id: z.string(),
  nameEn: z.string(),
  nameAr: z.string(),
  badge: z.string(),
  color: z.string(),
  mode: Mode,
  status: Status,
})
export const Station = z.object({
  id: z.string(),
  nameEn: z.string(),
  nameAr: z.string(),
  lat: z.number(),
  lon: z.number(),
  status: Status,
  lines: z.array(LineRef),
})
/** `services` lists each train pattern, so branching lines need no special case. */
export const LineDetail = LineRef.extend({ services: z.array(z.array(Station)) })
export const NearbyStation = Station.extend({ distanceM: z.number() })

export const RouteLeg = z.object({ line: LineRef, towards: Station, stops: z.array(Station).min(2) })
export const Fare = z.object({
  currency: z.literal('EGP'),
  total: z.number().nullable(),
  legs: z.array(z.object({ mode: Mode, stationsCounted: z.number(), price: z.number().nullable() })),
})
export const RoutePlan = z.object({
  routeId: z.string().nullable().optional(),
  requestedPreference: Preference,
  appliedPreference: Preference,
  estimateType: z.enum(['SCHEDULE_BASED', 'ESTIMATED', 'TOPOLOGY_ONLY']),
  durationSec: z.number().nullable(),
  stopCount: z.number(),
  transferCount: z.number(),
  legs: z.array(RouteLeg).min(1),
  fare: Fare,
})
export const FareTable = z.object({
  mode: Mode,
  effectiveFrom: z.string(),
  bands: z.array(z.object({ maxStations: z.number(), priceEgp: z.number() })),
})

/** A place near the metro. `station` is the one to use; the distance is a straight line. */
export const Place = z.object({
  id: z.string(),
  nameEn: z.string(),
  nameAr: z.string(),
  visitorStatus: z.literal('CLOSED').nullable(),
  statusCheckedOn: z.string().nullable(),
  station: z.object({ id: z.string(), nameEn: z.string(), nameAr: z.string() }),
  straightLineM: z.number(),
  sources: z.array(z.object({ title: z.string(), url: z.url({ protocol: /^https?$/ }) })),
})
export const AssistantReply = z.object({
  kind: z.enum(['ROUTE', 'ASK_ORIGIN', 'ASK_WHICH', 'ANSWER', 'PLACES', 'UNKNOWN']),
  text: z.string().nullable(),
  route: RoutePlan.nullable(),
  places: z.array(Place),
  stations: z.array(Station),
})

export const User = z.object({
  userId: z.string(),
  name: z.string(),
  email: z.string(),
  role: z.enum(['USER', 'ADMIN']),
  language: z.string(),
})
export const AuthResponse = z.object({
  accessToken: z.string(),
  accessTokenTtlSeconds: z.number(),
  user: User,
})
export const SavedRoute = z.object({
  routeId: z.string(),
  name: z.string().nullable(),
  durationSec: z.number().nullable(),
  stopCount: z.number().nullable(),
  transferCount: z.number().nullable(),
  estimateType: z.string().nullable(),
  fareEgp: z.number().nullable(),
  savedAt: z.string().nullable(),
  fromStationId: z.string().nullable(),
  toStationId: z.string().nullable(),
})
export const AdminOverview = z.object({
  users: z.number(),
  admins: z.number(),
  stations: z.number(),
  lines: z.number(),
  searches: z.number(),
  routes: z.number(),
  anonymousSessions: z.number(),
})
export const TopStation = z.object({
  stationId: z.string(),
  nameEn: z.string(),
  nameAr: z.string(),
  searchCount: z.number(),
})
export const TopTrip = z.object({
  fromStationId: z.string(),
  fromNameEn: z.string(),
  fromNameAr: z.string(),
  toStationId: z.string(),
  toNameEn: z.string(),
  toNameAr: z.string(),
  tripCount: z.number(),
})
export const PeakHour = z.object({
  hour: z.number(),
  dayOfWeek: z.number(),
  count: z.number(),
})
export const Interchange = z.object({
  stationId: z.string(),
  nameEn: z.string(),
  nameAr: z.string(),
  linesServed: z.number(),
  routesPassingThrough: z.number(),
})
export const AdminLandmark = z.object({
  landmarkId: z.string(),
  nameEn: z.string(),
  nameAr: z.string(),
  stationId: z.string().nullable(),
  stationNameEn: z.string().nullable(),
  stationNameAr: z.string().nullable(),
  distanceM: z.number().nullable(),
  visitorStatus: z.string().nullable(),
  nearbyStationCount: z.number(),
})
export const AdminUser = z.object({
  userId: z.string(),
  name: z.string(),
  email: z.string(),
  role: z.enum(['USER', 'ADMIN']),
  language: z.string(),
  createdAt: z.string().nullable(),
  lastLoginAt: z.string().nullable(),
  searchCount: z.number(),
  favoriteCount: z.number(),
  savedRouteCount: z.number(),
})
export const UserStationUsage = z.object({
  stationId: z.string(),
  nameEn: z.string(),
  nameAr: z.string(),
  count: z.number(),
  lastUsedAt: z.string().nullable(),
})

export const RecentSearch = z.object({
  searchId: z.string(),
  at: z.string().nullable(),
  optimization: Preference,
  originMethod: z.string().nullable(),
  fromStationId: z.string().nullable(),
  fromNameEn: z.string().nullable(),
  fromNameAr: z.string().nullable(),
  toStationId: z.string().nullable(),
  toNameEn: z.string().nullable(),
  toNameAr: z.string().nullable(),
})

export type Status = z.infer<typeof Status>
export type Mode = z.infer<typeof Mode>
export type Preference = z.infer<typeof Preference>
export type LineRef = z.infer<typeof LineRef>
export type Station = z.infer<typeof Station>
export type LineDetail = z.infer<typeof LineDetail>
export type NearbyStation = z.infer<typeof NearbyStation>
export type RouteLeg = z.infer<typeof RouteLeg>
export type Fare = z.infer<typeof Fare>
export type RoutePlan = z.infer<typeof RoutePlan>
export type FareTable = z.infer<typeof FareTable>
export type Place = z.infer<typeof Place>
export type AssistantReply = z.infer<typeof AssistantReply>
export type User = z.infer<typeof User>
export type AuthResponse = z.infer<typeof AuthResponse>
export type SavedRoute = z.infer<typeof SavedRoute>
export type RecentSearch = z.infer<typeof RecentSearch>
export type AdminOverview = z.infer<typeof AdminOverview>
export type TopStation = z.infer<typeof TopStation>
export type TopTrip = z.infer<typeof TopTrip>
export type PeakHour = z.infer<typeof PeakHour>
export type Interchange = z.infer<typeof Interchange>
export type AdminLandmark = z.infer<typeof AdminLandmark>
export type AdminUser = z.infer<typeof AdminUser>
export type UserStationUsage = z.infer<typeof UserStationUsage>
