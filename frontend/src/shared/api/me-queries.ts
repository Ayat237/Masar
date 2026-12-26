import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { api } from './client'

const favoritesKey = ['me', 'favorites'] as const
const routesKey = ['me', 'routes'] as const
const searchesKey = ['me', 'searches'] as const

export const useMyFavorites = () => useQuery({ queryKey: favoritesKey, queryFn: api.me.favorites })
export const useMySavedRoutes = () => useQuery({ queryKey: routesKey, queryFn: api.me.routes })
export const useMyRecentSearches = () => useQuery({ queryKey: searchesKey, queryFn: api.me.searches })

export function useAddFavorite() {
  const qc = useQueryClient()
  return useMutation({
    mutationFn: (stationId: string) => api.me.addFavorite(stationId),
    onSuccess: () => qc.invalidateQueries({ queryKey: favoritesKey }),
  })
}
export function useRemoveFavorite() {
  const qc = useQueryClient()
  return useMutation({
    mutationFn: (stationId: string) => api.me.removeFavorite(stationId),
    onSuccess: () => qc.invalidateQueries({ queryKey: favoritesKey }),
  })
}
export function useSaveRoute() {
  const qc = useQueryClient()
  return useMutation({
    mutationFn: ({ routeId, name }: { routeId: string; name?: string }) => api.me.saveRoute(routeId, name),
    onSuccess: () => qc.invalidateQueries({ queryKey: routesKey }),
  })
}
export function useRemoveSavedRoute() {
  const qc = useQueryClient()
  return useMutation({
    mutationFn: (routeId: string) => api.me.removeRoute(routeId),
    onSuccess: () => qc.invalidateQueries({ queryKey: routesKey }),
  })
}
