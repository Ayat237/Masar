import { useQuery } from '@tanstack/react-query'
import { useTranslation } from 'react-i18next'
import { Link } from 'react-router'
import { api } from '../../shared/api/client'
import { useFormat } from '../../shared/lib/format'
import { Failure, Loading } from '../../shared/ui'

const DOW = ['Sun', 'Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat']

export default function AdminAnalytics() {
  return (
    <>
      <TopStations />
      <TopTrips />
      <Interchanges />
      <PeakHours />
    </>
  )
}

function Section({ title, children }: { title: string; children: React.ReactNode }) {
  return (
    <section className="mt-10">
      <h2 className="mb-3 text-xl font-bold">{title}</h2>
      {children}
    </section>
  )
}

function TopStations() {
  const { t } = useTranslation()
  const { name } = useFormat()
  const { data, isPending, error } = useQuery({
    queryKey: ['admin', 'top-stations'],
    queryFn: () => api.admin.topStations(10),
    staleTime: 60_000,
  })
  return (
    <Section title={t('admin.topStations')}>
      {isPending && <Loading />}
      {error && <Failure error={error} />}
      {data && (
        <ol className="grid gap-1">
          {data.map((s, i) => (
            <li key={s.stationId} className="flex items-center gap-3 rounded-panel border border-soft bg-surface px-4 py-2">
              <span className="w-6 text-right font-bold text-muted tabular">{i + 1}.</span>
              <Link to={`/stations/${s.stationId}`} className="min-w-0 grow truncate hover:text-action">
                {name(s)}
              </Link>
              <span className="tabular text-muted">{s.searchCount.toLocaleString()}</span>
            </li>
          ))}
          {!data.length && <li className="text-muted">{t('admin.empty')}</li>}
        </ol>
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
  return (
    <Section title={t('admin.busyInterchanges')}>
      {isPending && <Loading />}
      {error && <Failure error={error} />}
      {data && (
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
      )}
    </Section>
  )
}

function PeakHours() {
  const { t } = useTranslation()
  const { data, isPending, error } = useQuery({
    queryKey: ['admin', 'peak-hours'],
    queryFn: api.admin.peakHours,
    staleTime: 60_000,
  })
  return (
    <Section title={t('admin.peakHours')}>
      {isPending && <Loading />}
      {error && <Failure error={error} />}
      {data && (() => {
        const grid: number[][] = Array.from({ length: 7 }, () => Array(24).fill(0))
        let max = 0
        for (const p of data) {
          const d = Math.max(0, Math.min(6, p.dayOfWeek))
          const h = Math.max(0, Math.min(23, p.hour))
          grid[d][h] = p.count
          if (p.count > max) max = p.count
        }
        return (
          <div className="overflow-x-auto">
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
                    <th className="pe-2 text-end text-muted font-normal">{DOW[d]}</th>
                    {row.map((v, h) => {
                      const alpha = max > 0 ? v / max : 0
                      return (
                        <td
                          key={h}
                          className="h-6 w-6 border border-ground tabular"
                          style={{ background: alpha > 0 ? `rgba(11, 110, 79, ${Math.max(alpha, 0.08)})` : 'transparent' }}
                          title={`${DOW[d]} ${h}:00 — ${v}`}
                        />
                      )
                    })}
                  </tr>
                ))}
              </tbody>
            </table>
            <p className="mt-2 text-xs text-muted">{t('admin.peakHoursHint')}</p>
          </div>
        )
      })()}
    </Section>
  )
}
