import type { Station } from '../../shared/api/schemas'

/** Services that start the same way share a trunk; each branch repeats the junction station. */
export function splitServices(services: Station[][]) {
  if (services.length < 2) return { trunk: services[0] ?? [], branches: [] }
  let n = 0
  while (services.every((s) => s[n] && s[n].id === services[0][n].id)) n++
  return { trunk: services[0].slice(0, n), branches: services.map((s) => s.slice(Math.max(n - 1, 0))) }
}
