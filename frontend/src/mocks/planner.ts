import type { Fare, Mode, Preference, RouteLeg, RoutePlan, Station } from '../shared/api/schemas'
import { fares, lines, stations } from './network'

/** Stand-in for the backend planner. One node per station per train service. */
type Node = { line: number; service: number; index: number }
const key = (n: Node) => `${n.line}/${n.service}/${n.index}`
const at = (n: Node) => lines[n.line].services[n.service][n.index]

const byStation = new Map<string, Node[]>()
lines.forEach((l, line) =>
  l.services.forEach((s, service) =>
    s.forEach((st, index) => byStation.set(st.id, [...(byStation.get(st.id) ?? []), { line, service, index }])),
  ),
)

const COST = { FEWEST_STOPS: [1, 0.01], FEWEST_TRANSFERS: [0.01, 1] } as const

export function plan(from: string, to: string, requested: Preference): RoutePlan | null {
  // The sample data has no travel times, so "fastest" cannot be calculated.
  const applied = requested === 'FASTEST' ? 'FEWEST_STOPS' : requested
  const [ride, change] = COST[applied]
  const best = new Map<string, { cost: number; node: Node; prev?: string }>()
  const open = new Set<string>()
  for (const node of byStation.get(from) ?? []) {
    best.set(key(node), { cost: 0, node })
    open.add(key(node))
  }
  let end: string | undefined
  while (open.size) {
    const k = [...open].reduce((a, b) => (best.get(b)!.cost < best.get(a)!.cost ? b : a))
    open.delete(k)
    const { cost, node } = best.get(k)!
    if (at(node).id === to) {
      end = k
      break
    }
    const next: [Node, number][] = [
      ...[-1, 1].map((d): [Node, number] => [{ ...node, index: node.index + d }, ride]).filter(([n]) => at(n)),
      ...byStation.get(at(node).id)!.map((n): [Node, number] => [n, change]),
    ]
    for (const [n, c] of next) {
      if (at(n).status !== 'OPEN') continue
      const nk = key(n)
      if (cost + c < (best.get(nk)?.cost ?? Infinity)) {
        best.set(nk, { cost: cost + c, node: n, prev: k })
        open.add(nk)
      }
    }
  }
  if (!end) return null

  const path: Node[] = []
  for (let k: string | undefined = end; k; k = best.get(k)!.prev) path.unshift(best.get(k)!.node)

  const legs: RouteLeg[] = []
  let start = 0
  for (let i = 1; i <= path.length; i++) {
    const same = i < path.length && path[i].line === path[start].line && path[i].service === path[start].service
    if (same) continue
    const part = path.slice(start, i)
    if (part.length > 1) {
      const { services, ...line } = lines[part[0].line]
      const service = services[part[0].service]
      const towards = part[1].index > part[0].index ? service[service.length - 1] : service[0]
      legs.push({ line, towards, stops: part.map(at) })
    }
    start = i
  }
  return {
    requestedPreference: requested,
    appliedPreference: applied,
    estimateType: 'TOPOLOGY_ONLY',
    durationSec: null,
    stopCount: legs.reduce((n, l) => n + l.stops.length - 1, 0),
    transferCount: legs.length - 1,
    legs,
    fare: price(legs),
  }
}

/** Counting excludes the boarding station; the official rule is still an open question. */
function price(legs: RouteLeg[]): Fare {
  const counted = new Map<Mode, number>()
  for (const l of legs) counted.set(l.line.mode, (counted.get(l.line.mode) ?? 0) + l.stops.length - 1)
  const parts = [...counted].map(([mode, stationsCounted]) => ({
    mode,
    stationsCounted,
    price: fares.find((f) => f.mode === mode)?.bands.find((b) => b.maxStations >= stationsCounted)?.priceEgp ?? null,
  }))
  const total = parts.some((p) => p.price === null) ? null : parts.reduce((n, p) => n + p.price!, 0)
  return { currency: 'EGP', total, legs: parts }
}

const normalise = (s: string) =>
  s
    .toLowerCase()
    .replace(/[\u064B-\u0652]/g, '')
    .replace(/[أإآ]/g, 'ا')
    .replace(/ة/g, 'ه')
    .replace(/ى/g, 'ي')
    .replace(/\b(el|al)\b[\s-]*/g, '')
    .replace(/[^\p{L}\d]/gu, '')

function distance(a: string, b: string) {
  let row = Array.from({ length: b.length + 1 }, (_, i) => i)
  for (let i = 1; i <= a.length; i++) {
    const next = [i]
    for (let j = 1; j <= b.length; j++)
      next[j] = Math.min(row[j] + 1, next[j - 1] + 1, row[j - 1] + (a[i - 1] === b[j - 1] ? 0 : 1))
    row = next
  }
  return row[b.length]
}

export function search(q: string): Station[] {
  const all = [...stations.values()]
  const n = normalise(q)
  if (!n) return all
  const score = (s: Station) =>
    Math.min(
      ...[s.nameEn, s.nameAr].map((name) => {
        const m = normalise(name)
        if (m.startsWith(n)) return 0
        if (m.includes(n)) return 1
        const typos = n.length < 4 ? Infinity : distance(n, m.slice(0, Math.max(n.length, m.length > n.length + 2 ? n.length : m.length)))
        return typos <= 2 ? 1 + typos : Infinity
      }),
    )
  return all
    .map((s) => [score(s), s] as const)
    .filter(([x]) => x < Infinity)
    .sort((a, b) => a[0] - b[0])
    .map(([, s]) => s)
}

export function nearby(lat: number, lon: number, limit: number) {
  const rad = Math.PI / 180
  const metres = (s: Station) => {
    const h =
      Math.sin(((s.lat - lat) * rad) / 2) ** 2 +
      Math.cos(lat * rad) * Math.cos(s.lat * rad) * Math.sin(((s.lon - lon) * rad) / 2) ** 2
    return 2 * 6_371_000 * Math.asin(Math.sqrt(h))
  }
  return [...stations.values()]
    .filter((s) => s.status === 'OPEN')
    .map((s) => ({ ...s, distanceM: Math.round(metres(s)) }))
    .sort((a, b) => a.distanceM - b.distanceM)
    .slice(0, limit)
}
