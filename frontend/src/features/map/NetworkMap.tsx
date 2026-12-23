import { LngLatBounds, Map as GlMap, Marker, NavigationControl, setWorkerUrl, type GeoJSONSource, type StyleSpecification } from 'maplibre-gl'
import 'maplibre-gl/dist/maplibre-gl.css'
import workerUrl from 'maplibre-gl/dist/maplibre-gl-worker.mjs?url'
import { useEffect, useRef, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { useTheme } from '../../app/theme'
import type { LineDetail, RoutePlan, Station } from '../../shared/api/schemas'

// Vite moves the library file, so MapLibre cannot find its worker by itself.
setWorkerUrl(workerUrl)

type Point = { lat: number; lon: number }
type Props = { lines: LineDetail[]; plan?: RoutePlan; point: Point | null; picking: boolean; onPick: (p: Point) => void }

// Development choice; the production tile provider is still an open decision.
const TILES = { light: 'https://tiles.openfreemap.org/styles/positron', dark: 'https://tiles.openfreemap.org/styles/dark' }
const COLORS = { light: { ink: '#08161f', surface: '#ffffff', ground: '#edf4f5' }, dark: { ink: '#e8f3f2', surface: '#0f222a', ground: '#071318' } }

const xy = (s: Station): [number, number] => [s.lon, s.lat]
const lineFeature = (stops: Station[], color: string) => ({
  type: 'Feature' as const,
  properties: { color },
  geometry: { type: 'LineString' as const, coordinates: stops.map(xy) },
})
const pointFeature = (s: Station, change: boolean) => ({
  type: 'Feature' as const,
  properties: { nameEn: s.nameEn, nameAr: s.nameAr, change },
  geometry: { type: 'Point' as const, coordinates: xy(s) },
})
const collection = <T,>(features: T[]) => ({ type: 'FeatureCollection' as const, features })

async function loadStyle(theme: 'light' | 'dark'): Promise<{ style: StyleSpecification; ok: boolean }> {
  try {
    const res = await fetch(TILES[theme], { signal: AbortSignal.timeout(8000) })
    if (!res.ok) throw new Error(String(res.status))
    return { style: (await res.json()) as StyleSpecification, ok: true }
  } catch {
    return {
      ok: false,
      style: { version: 8, sources: {}, layers: [{ id: 'bg', type: 'background', paint: { 'background-color': COLORS[theme].ground } }] },
    }
  }
}

export default function NetworkMap({ lines, plan, point, picking, onPick }: Props) {
  const { t, i18n } = useTranslation()
  const theme = useTheme()
  const box = useRef<HTMLDivElement>(null)
  const [map, setMap] = useState<GlMap | null>(null)
  const [noTiles, setNoTiles] = useState(false)
  const pick = useRef({ picking, onPick })
  useEffect(() => {
    pick.current = { picking, onPick }
  })

  // Rebuilt on theme change: the basemap and every layer colour differ.
  useEffect(() => {
    let live = true
    let m: GlMap | undefined
    void loadStyle(theme).then(({ style, ok }) => {
      if (!live || !box.current) return
      setNoTiles(!ok)
      const c = COLORS[theme]
      m = new GlMap({ container: box.current, style, center: [31.26, 30.055], zoom: 10.6, attributionControl: { compact: true } })
      m.addControl(new NavigationControl({ showCompass: false }), 'bottom-right')
      m.on('click', (e) => {
        if (pick.current.picking) pick.current.onPick({ lat: e.lngLat.lat, lon: e.lngLat.lng })
      })
      m.on('load', () => {
        if (!live || !m) return
        for (const id of ['network', 'route', 'stations', 'route-stations']) m.addSource(id, { type: 'geojson', data: collection([]) })
        // The stock dark basemap is neutral black; tint it to match the app.
        if (ok && theme === 'dark')
          for (const l of m.getStyle().layers) {
            if (l.type === 'background') m.setPaintProperty(l.id, 'background-color', '#0a1b22')
            else if (l.type === 'fill' && l.id.startsWith('water')) m.setPaintProperty(l.id, 'fill-color', '#12404d')
          }
        const round = { 'line-cap': 'round', 'line-join': 'round' } as const
        m.addLayer({ id: 'network', type: 'line', source: 'network', layout: round, paint: { 'line-color': ['get', 'color'], 'line-width': 4 } })
        m.addLayer({
          id: 'stations', type: 'circle', source: 'stations',
          paint: { 'circle-radius': ['case', ['get', 'change'], 5.5, 3.2], 'circle-color': c.surface, 'circle-stroke-color': c.ink, 'circle-stroke-width': 1.5 },
        })
        m.addLayer({ id: 'route-case', type: 'line', source: 'route', layout: round, paint: { 'line-color': c.surface, 'line-width': 12 } })
        m.addLayer({ id: 'route', type: 'line', source: 'route', layout: round, paint: { 'line-color': ['get', 'color'], 'line-width': 7 } })
        m.addLayer({
          id: 'route-stations', type: 'circle', source: 'route-stations',
          paint: { 'circle-radius': 8, 'circle-color': c.surface, 'circle-stroke-color': c.ink, 'circle-stroke-width': 3 },
        })
        if (ok)
          for (const [source, minzoom] of [['stations', 12], ['route-stations', 0]] as const)
            m.addLayer({
              id: `${source}-labels`, type: 'symbol', source, minzoom,
              layout: { 'text-field': ['get', 'nameEn'], 'text-font': ['Noto Sans Bold'], 'text-size': source === 'stations' ? 12 : 15, 'text-anchor': 'bottom', 'text-offset': [0, -0.9] },
              paint: { 'text-color': c.ink, 'text-halo-color': c.surface, 'text-halo-width': 2 },
            })
        setMap(m)
      })
    })
    return () => {
      live = false
      setMap(null)
      m?.remove()
    }
  }, [theme])

  useEffect(() => {
    if (!map) return
    const set = (id: string, data: Parameters<GeoJSONSource['setData']>[0]) => map.getSource<GeoJSONSource>(id)?.setData(data)
    const all = new Map(lines.flatMap((l) => l.services.flat()).map((s) => [s.id, s]))
    set('network', collection(lines.flatMap((l) => l.services.map((s) => lineFeature(s, l.color)))))
    set('stations', collection([...all.values()].map((s) => pointFeature(s, s.lines.length > 1))))
    set('route', collection(plan?.legs.map((l) => lineFeature(l.stops, l.line.color)) ?? []))
    const keys = plan ? [...plan.legs.map((l) => l.stops[0]), plan.legs.at(-1)!.stops.at(-1)!] : []
    set('route-stations', collection(keys.map((s) => pointFeature(s, true))))
    map.setPaintProperty('network', 'line-opacity', plan ? 0.25 : 1)
    for (const p of ['circle-opacity', 'circle-stroke-opacity'] as const) map.setPaintProperty('stations', p, plan ? 0.3 : 1)
    if (plan) {
      const stops = plan.legs.flatMap((l) => l.stops)
      const b = stops.reduce((x, s) => x.extend(xy(s)), new LngLatBounds(xy(stops[0]), xy(stops[0])))
      map.fitBounds(b, { padding: 70, maxZoom: 14, animate: !matchMedia('(prefers-reduced-motion: reduce)').matches })
    }
  }, [map, lines, plan])

  useEffect(() => {
    if (!map) return
    const ar = i18n.language === 'ar'
    for (const layer of map.getStyle().layers) {
      if (layer.type !== 'symbol' || !layer.layout?.['text-field']) continue
      if (layer.id.endsWith('stations-labels')) map.setLayoutProperty(layer.id, 'text-field', ['get', ar ? 'nameAr' : 'nameEn'])
      else if (JSON.stringify(layer.layout['text-field']).includes('name'))
        map.setLayoutProperty(layer.id, 'text-field', ['coalesce', ['get', ar ? 'name:ar' : 'name:en'], ['get', 'name']])
    }
  }, [map, i18n.language])

  useEffect(() => {
    if (!map || !point) return
    const marker = new Marker({ color: '#0b6e4f' }).setLngLat([point.lon, point.lat]).addTo(map)
    map.easeTo({ center: [point.lon, point.lat], zoom: Math.max(map.getZoom(), 12) })
    return () => void marker.remove()
  }, [map, point])

  return (
    <div className="relative h-full" dir="ltr">
      <div ref={box} role="region" aria-label={t('map.label')} className={`h-full bg-ground ${picking ? '[&_canvas]:cursor-crosshair!' : ''}`} />
      {noTiles && (
        <p dir="auto" className="absolute start-3 top-3 rounded-control border border-strong bg-surface px-3 py-2 text-sm">
          {t('map.failed')}
        </p>
      )}
    </div>
  )
}
