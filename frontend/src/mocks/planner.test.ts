import { expect, test } from 'vitest'
import { splitServices } from '../features/lines/split'
import { RoutePlan } from '../shared/api/schemas'
import { lines, stations } from './network'
import { nearby, plan, search } from './planner'

test('direct trip on one line', () => {
  const r = plan('SADAT', 'DOKKI', 'FEWEST_STOPS')!
  expect(r).toMatchObject({ stopCount: 2, transferCount: 0, fare: { total: 10 } })
  expect(r.legs[0].towards.id).toBe('EL_MOUNIB')
})

test('fewest changes never has more changes than fewest stops', () => {
  const ids = [...stations.keys()].filter((_, i) => i % 7 === 0)
  for (const a of ids)
    for (const b of ids)
      if (a !== b) {
        const c = plan(a, b, 'FEWEST_TRANSFERS')!
        const s = plan(a, b, 'FEWEST_STOPS')!
        expect(c.transferCount).toBeLessThanOrEqual(s.transferCount)
        expect(s.stopCount).toBeLessThanOrEqual(c.stopCount)
        for (const leg of c.legs) expect(leg.stops.length).toBeGreaterThan(1)
        c.legs.slice(1).forEach((l, i) => expect(l.stops[0].id).toBe(c.legs[i].stops.at(-1)!.id))
      }
})

test('travelling between Line 3 branches needs a change at Kit Kat', () => {
  const r = plan('IMBABA', 'TAWFIKIA', 'FEWEST_STOPS')!
  expect(r.transferCount).toBe(1)
  expect(r.legs[1].stops[0].id).toBe('KIT_KAT')
})

test('metro plus monorail has two tickets, and fastest falls back without times', () => {
  const r = RoutePlan.parse(plan('SADAT', 'JUSTICE_CITY', 'FASTEST'))
  expect(r.fare.legs.map((l) => l.mode)).toEqual(['METRO', 'MONORAIL'])
  expect(r.durationSec).toBeNull()
  expect(r.appliedPreference).toBe('FEWEST_STOPS')
})

test('search tolerates spelling and Arabic letter variants', () => {
  expect(search('Sadaat')[0].id).toBe('SADAT')
  expect(search('shohada')[0].id).toBe('AL_SHOHADAA')
  expect(search('العتبه')[0].id).toBe('ATTABA')
  expect(search('الاوبرا')[0].id).toBe('OPERA')
  expect(search('zzzzzz')).toEqual([])
})

test('nearest stations are ordered', () => {
  const r = nearby(30.0444, 31.2357, 3)
  expect(r[0].id).toBe('SADAT')
  expect(r[0].distanceM).toBeLessThan(r[1].distanceM)
})

test('line 3 splits into a trunk and two branches', () => {
  const { trunk, branches } = splitServices(lines.find((l) => l.id === 'L3')!.services)
  expect(trunk.at(-1)!.id).toBe('KIT_KAT')
  expect(branches.map((b) => b[0].id)).toEqual(['KIT_KAT', 'KIT_KAT'])
})
