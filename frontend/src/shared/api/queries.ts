import { useQuery } from '@tanstack/react-query'
import { api, type PlanRequest } from './client'

const HOUR = 3_600_000

export const useLines = () => useQuery({ queryKey: ['lines'], queryFn: api.lines, staleTime: HOUR })
export const useStations = () =>
  useQuery({ queryKey: ['stations'], queryFn: () => api.stations(), staleTime: HOUR })
export const useFares = () => useQuery({ queryKey: ['fares'], queryFn: api.fares, staleTime: HOUR })

/**
 * Each request is recorded by the backend as one trip search, so this query must
 * never refetch or retry by itself.
 */
export const usePlan = (req: PlanRequest | null) =>
  useQuery({
    queryKey: ['plan', req],
    queryFn: () => api.plan(req!),
    enabled: req !== null,
    staleTime: Infinity,
    retry: false,
    refetchOnMount: false,
    refetchOnWindowFocus: false,
    refetchOnReconnect: false,
  })
