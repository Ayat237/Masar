import { useQuery } from '@tanstack/react-query'
import { Ban, MapPin, Sparkles } from 'lucide-react'
import { useMemo } from 'react'
import { useTranslation } from 'react-i18next'
import { Link } from 'react-router'
import {
  Area, AreaChart, Bar, BarChart, CartesianGrid, Cell, Legend,
  ResponsiveContainer, Tooltip, XAxis, YAxis,
} from 'recharts'
import { api } from '../../shared/api/client'
import { useFormat } from '../../shared/lib/format'
import { Failure, Loading } from '../../shared/ui'

// Backend sends Neo4j ISO-8601 dayOfWeek: Monday = 1 .. Sunday = 7.
// Index 0 of our arrays = Monday.
const ISO_WEEK = [1, 2, 3, 4, 5, 6, 7]

/** Localised short weekday labels, anchored to Jan 1 2024 which was a Monday. */
function useDayLabels(lang: string) {
  return useMemo(() => {
    const fmt = new Intl.DateTimeFormat(lang, { weekday: 'short', timeZone: 'UTC' })
    return ISO_WEEK.map((_, i) => fmt.format(new Date(Date.UTC(2024, 0, 1 + i))))
  }, [lang])
}

export default function AdminAnalytics() {
  return (
    <>
      <TopStationsChart />
      <PeakHoursChart />
      <TopTrips />
      <Interchanges />
      <Landmarks />
      <PeakHoursHeatmap />
    </>
  )
}

function Section({ title, subtitle, children }: { title: string; subtitle?: string; children: React.ReactNode }) {
  return (
    <section className="mt-10">
      <h2 className="text-xl font-bold">{title}</h2>
      {subtitle && <p className="mb-3 text-sm text-muted">{subtitle}</p>}
      {!subtitle && <div className="mb-3" />}
      {children}
    </section>
  )
}

function TopStationsChart() {
  const { t } = useTranslation()
  const { name } = useFormat()
  const { data, isPending, error } = useQuery({
    queryKey: ['admin', 'top-stations'],
    queryFn: () => api.admin.topStations(10),
    staleTime: 60_000,
  })

  const chartData = useMemo(() =>
    (data ?? []).map((s) => ({ name: name(s), stationId: s.stationId, count: s.searchCount })),
    [data, name],
  )
  const max = chartData.reduce((m, d) => (d.count > m ? d.count : m), 0)

  return (
    <Section title={t('admin.topStations')} subtitle={t('admin.topStationsHint')}>
      {isPending && <Loading />}
      {error && <Failure error={error} />}
      {data && (
        <div className="rounded-panel border border-soft bg-surface p-4">
          {chartData.length === 0 ? (
            <p className="text-muted">{t('admin.empty')}</p>
          ) : (
            <ResponsiveContainer width="100%" height={Math.max(260, chartData.length * 34)}>
              <BarChart data={chartData} layout="vertical" margin={{ top: 4, right: 24, bottom: 4, left: 8 }}>
                <CartesianGrid horizontal={false} stroke="var(--border-soft, #e5e7eb)" />
                <XAxis type="number" allowDecimals={false} stroke="var(--muted, #6b7280)" fontSize={12} />
                <YAxis type="category" dataKey="name" width={150} stroke="var(--muted, #6b7280)" fontSize={12} tick={{ fill: 'currentColor' }} />
                <Tooltip
                  formatter={(v: number) => [v.toLocaleString(), t('admin.searches')]}
                  cursor={{ fill: 'rgba(11, 79, 108, 0.08)' }}
                  contentStyle={{ background: 'var(--surface)', border: '1px solid var(--border-soft, #e5e7eb)', borderRadius: 8 }}
                />
                <Bar dataKey="count" radius={[0, 6, 6, 0]}>
                  {chartData.map((d) => (
                    <Cell key={d.stationId} fill={d.count === max ? 'var(--accent, #0B6E4F)' : 'var(--action, #0B4F6C)'} />
                  ))}
                </Bar>
              </BarChart>
            </ResponsiveContainer>
          )}
        </div>
      )}
    </Section>
  )
}

function PeakHoursChart() {
  const { t } = useTranslation()
  const { data, isPending, error } = useQuery({
    queryKey: ['admin', 'peak-hours'],
    queryFn: api.admin.peakHours,
    staleTime: 60_000,
  })

  const { byHour, peak, totalSearches } = useMemo(() => {
    const hours = Array.from({ length: 24 }, (_, h) => ({ hour: h, count: 0, label: `${h.toString().padStart(2, '0')}:00` }))
    let total = 0
    for (const p of data ?? []) {
      if (p.hour >= 0 && p.hour < 24) {
        hours[p.hour].count += p.count
        total += p.count
      }
    }
    const peak = hours.reduce((a, b) => (b.count > a.count ? b : a), hours[0])
    return { byHour: hours, peak, totalSearches: total }
  }, [data])

  return (
    <Section title={t('admin.peakHoursByHour')} subtitle={t('admin.peakHoursByHourHint')}>
      {isPending && <Loading />}
      {error && <Failure error={error} />}
      {data && (
        <div className="rounded-panel border border-soft bg-surface p-4">
          <div className="mb-3 flex flex-wrap gap-2 text-sm">
            <span className="inline-flex items-center gap-2 rounded-label bg-accent/10 px-3 py-1.5 text-accent">
              <Sparkles size={14} aria-hidden />
              {t('admin.busiestHour', { hour: peak.label, count: peak.count.toLocaleString() })}
            </span>
            <span className="inline-flex items-center gap-2 rounded-label bg-ground px-3 py-1.5 text-muted">
              {t('admin.totalSearches', { count: totalSearches.toLocaleString() })}
            </span>
          </div>
          <ResponsiveContainer width="100%" height={240}>
            <AreaChart data={byHour} margin={{ top: 8, right: 16, bottom: 4, left: -16 }}>
              <defs>
                <linearGradient id="peakFill" x1="0" y1="0" x2="0" y2="1">
                  <stop offset="0%" stopColor="var(--accent, #0B6E4F)" stopOpacity={0.5} />
                  <stop offset="100%" stopColor="var(--accent, #0B6E4F)" stopOpacity={0.02} />
                </linearGradient>
              </defs>
              <CartesianGrid stroke="var(--border-soft, #e5e7eb)" strokeDasharray="3 3" />
              <XAxis dataKey="label" interval={1} stroke="var(--muted, #6b7280)" fontSize={11} />
              <YAxis allowDecimals={false} stroke="var(--muted, #6b7280)" fontSize={11} />
              <Tooltip
                formatter={(v: number) => [v.toLocaleString(), t('admin.searches')]}
                contentStyle={{ background: 'var(--surface)', border: '1px solid var(--border-soft, #e5e7eb)', borderRadius: 8 }}
              />
              <Area type="monotone" dataKey="count" stroke="var(--accent, #0B6E4F)" strokeWidth={2.5} fill="url(#peakFill)" />
            </AreaChart>
          </ResponsiveContainer>
        </div>
      )}
    </Section>
  )
}

function TopTrips() {
  const { t } = useTranslation()
  const { lang } = useFormat()
  const { data, isPending, error } = useQuery({
    queryKey: ['admin', 'top-trips'],
    queryFn: () => api.admin.topTrips(10),
    staleTime: 60_000,
  })
  return (
    <Section title={t('admin.topTrips')}>
      {isPending && <Loading />}
      {error && <Failure error={error} />}
      {data && (
        <ol className="grid gap-1">
          {data.map((trip, i) => (
            <li key={`${trip.fromStationId}:${trip.toStationId}`} className="flex items-center gap-3 rounded-panel border border-soft bg-surface px-4 py-2">
              <span className="w-6 text-right font-bold text-muted tabular">{i + 1}.</span>
              <span className="min-w-0 grow truncate">
                {t('planner.trip', {
                  from: lang === 'ar' ? trip.fromNameAr : trip.fromNameEn,
                  to: lang === 'ar' ? trip.toNameAr : trip.toNameEn,
                })}
              </span>
              <span className="tabular text-muted">{trip.tripCount.toLocaleString()}</span>
            </li>
          ))}
          {!data.length && <li className="text-muted">{t('admin.empty')}</li>}
        </ol>
      )}
    </Section>
  )
}

function Interchanges() {
  const { t } = useTranslation()
  const { name } = useFormat()
  const { data, isPending, error } = useQuery({
    queryKey: ['admin', 'interchanges'],
    queryFn: () => api.admin.interchanges(10),
    staleTime: 60_000,
  })

  const chartData = useMemo(() =>
    (data ?? []).map((i) => ({
      name: name(i),
      stationId: i.stationId,
      lines: i.linesServed,
      routes: i.routesPassingThrough,
    })),
    [data, name],
  )

  return (
    <Section title={t('admin.busyInterchanges')} subtitle={t('admin.interchangesHint')}>
      {isPending && <Loading />}
      {error && <Failure error={error} />}
      {data && (
        <div className="grid gap-4 lg:grid-cols-[1fr_auto]">
          <div className="rounded-panel border border-soft bg-surface p-4">
            {chartData.length === 0 ? (
              <p className="text-muted">{t('admin.empty')}</p>
            ) : (
              <ResponsiveContainer width="100%" height={Math.max(240, chartData.length * 32)}>
                <BarChart data={chartData} layout="vertical" margin={{ top: 4, right: 20, bottom: 4, left: 8 }}>
                  <CartesianGrid horizontal={false} stroke="var(--border-soft, #e5e7eb)" />
                  <XAxis type="number" allowDecimals={false} stroke="var(--muted, #6b7280)" fontSize={12} />
                  <YAxis type="category" dataKey="name" width={140} stroke="var(--muted, #6b7280)" fontSize={12} />
                  <Tooltip
                    contentStyle={{ background: 'var(--surface)', border: '1px solid var(--border-soft, #e5e7eb)', borderRadius: 8 }}
                  />
                  <Legend wrapperStyle={{ fontSize: 12 }} />
                  <Bar dataKey="routes" name={t('admin.routes')} fill="var(--accent, #0B6E4F)" radius={[0, 4, 4, 0]} />
                  <Bar dataKey="lines" name={t('admin.lines')} fill="var(--action, #0B4F6C)" radius={[0, 4, 4, 0]} />
                </BarChart>
              </ResponsiveContainer>
            )}
          </div>
          <div className="min-w-[260px] overflow-x-auto rounded-panel border border-soft bg-surface p-4">
            <table className="w-full text-sm">
              <thead>
                <tr className="border-b border-soft text-muted">
                  <th className="py-2 text-start font-medium">{t('admin.station')}</th>
                  <th className="py-2 text-end font-medium">{t('admin.lines')}</th>
                  <th className="py-2 text-end font-medium">{t('admin.routes')}</th>
                </tr>
              </thead>
              <tbody>
                {data.map((i) => (
                  <tr key={i.stationId} className="border-b border-soft">
                    <td className="py-2">
                      <Link to={`/stations/${i.stationId}`} className="hover:text-action">{name(i)}</Link>
                    </td>
                    <td className="py-2 text-end tabular">{i.linesServed}</td>
                    <td className="py-2 text-end tabular">{i.routesPassingThrough.toLocaleString()}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>
      )}
    </Section>
  )
}

function Landmarks() {
  const { t } = useTranslation()
  const { lang, name, distance } = useFormat()
  const { data, isPending, error } = useQuery({
    queryKey: ['admin', 'landmarks'],
    queryFn: () => api.admin.landmarks(30),
    staleTime: 60_000,
  })
  return (
    <Section title={t('admin.landmarks')} subtitle={t('admin.landmarksHint')}>
      {isPending && <Loading />}
      {error && <Failure error={error} />}
      {data && (data.length === 0 ? (
        <div className="rounded-panel border border-soft bg-surface p-4 text-muted">
          {t('admin.landmarksEmpty')}
        </div>
      ) : (
        <div className="overflow-x-auto rounded-panel border border-soft bg-surface">
          <table className="w-full text-sm">
            <thead>
              <tr className="border-b border-soft text-muted">
                <th className="px-4 py-2 text-start font-medium">{t('admin.landmark')}</th>
                <th className="px-4 py-2 text-start font-medium">{t('admin.nearestStation')}</th>
                <th className="px-4 py-2 text-end font-medium">{t('admin.distance')}</th>
                <th className="px-4 py-2 text-end font-medium">{t('admin.nearbyStations')}</th>
                <th className="px-4 py-2 text-start font-medium">{t('admin.status')}</th>
              </tr>
            </thead>
            <tbody>
              {data.map((l) => {
                const stationName = (lang === 'ar' ? l.stationNameAr : l.stationNameEn) ?? '—'
                return (
                  <tr key={l.landmarkId} className="border-b border-soft">
                    <td className="px-4 py-2">
                      <div className="flex items-center gap-2">
                        <MapPin size={14} className="text-action" aria-hidden />
                        <span>{name(l)}</span>
                      </div>
                    </td>
                    <td className="px-4 py-2">
                      {l.stationId ? (
                        <Link to={`/stations/${l.stationId}`} className="hover:text-action">{stationName}</Link>
                      ) : (
                        <span className="text-muted">—</span>
                      )}
                    </td>
                    <td className="px-4 py-2 text-end tabular text-muted">{l.distanceM != null ? distance(l.distanceM) : '—'}</td>
                    <td className="px-4 py-2 text-end tabular">{l.nearbyStationCount}</td>
                    <td className="px-4 py-2">
                      {l.visitorStatus === 'CLOSED' ? (
                        <span className="inline-flex items-center gap-1 rounded-label bg-danger-bg px-2 py-0.5 text-xs text-danger">
                          <Ban size={12} aria-hidden /> {t('admin.closed')}
                        </span>
                      ) : (
                        <span className="text-sm text-muted">{t('admin.open')}</span>
                      )}
                    </td>
                  </tr>
                )
              })}
            </tbody>
          </table>
        </div>
      ))}
    </Section>
  )
}

function PeakHoursHeatmap() {
  const { t, i18n } = useTranslation()
  const dowLabels = useDayLabels(i18n.language)
  const { data, isPending, error } = useQuery({
    queryKey: ['admin', 'peak-hours'],
    queryFn: api.admin.peakHours,
    staleTime: 60_000,
  })
  return (
    <Section title={t('admin.peakHours')} subtitle={t('admin.peakHoursHint')}>
      {isPending && <Loading />}
      {error && <Failure error={error} />}
      {data && (() => {
        // Neo4j sends dayOfWeek 1..7 (Mon=1 .. Sun=7). Map to index 0..6.
        const grid: number[][] = Array.from({ length: 7 }, () => Array(24).fill(0))
        let max = 0
        for (const p of data) {
          const d = p.dayOfWeek >= 1 && p.dayOfWeek <= 7 ? p.dayOfWeek - 1 : -1
          const h = Math.max(0, Math.min(23, p.hour))
          if (d < 0) continue
          grid[d][h] = p.count
          if (p.count > max) max = p.count
        }
        return (
          <div className="overflow-x-auto rounded-panel border border-soft bg-surface p-4">
            <table className="text-[11px]">
              <thead>
                <tr>
                  <th />
                  {Array.from({ length: 24 }, (_, h) => (
                    <th key={h} className="w-6 py-1 text-muted">{h}</th>
                  ))}
                </tr>
              </thead>
              <tbody>
                {grid.map((row, d) => (
                  <tr key={d}>
                    <th className="pe-2 text-end text-muted font-normal">{dowLabels[d]}</th>
                    {row.map((v, h) => {
                      const alpha = max > 0 ? v / max : 0
                      return (
                        <td
                          key={h}
                          className="h-6 w-6 border border-ground tabular"
                          style={{ background: alpha > 0 ? `rgba(11, 110, 79, ${Math.max(alpha, 0.08)})` : 'transparent' }}
                          title={`${dowLabels[d]} ${h}:00 — ${v.toLocaleString()}`}
                        />
                      )
                    })}
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )
      })()}
    </Section>
  )
}
