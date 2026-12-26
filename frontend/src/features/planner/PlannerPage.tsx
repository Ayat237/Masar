import { useMutation } from '@tanstack/react-query'
import { ArrowLeft, ArrowUpDown, LocateFixed, Map as MapIcon, MapPin, Pencil } from 'lucide-react'
import { lazy, Suspense, useEffect, useMemo, useRef, useState, type FormEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { useLocation, useNavigate, useSearchParams } from 'react-router'
import { api } from '../../shared/api/client'
import { useLines, usePlan, useStations } from '../../shared/api/queries'
import { Preference, type Station } from '../../shared/api/schemas'
import { useFormat } from '../../shared/lib/format'
import { currentPosition, FAR_M } from '../../shared/lib/location'
import { Button, Failure, LineBadge, Loading, Notice } from '../../shared/ui'
import { SaveRouteButton } from '../account/SaveRouteButton'
import { FareTicket } from './FareTicket'
import { JourneySummary } from './JourneySummary'
import { RouteStrip } from './RouteStrip'
import { StationCombobox } from './StationCombobox'

const NetworkMap = lazy(() => import('../map/NetworkMap'))
type Errors = { from?: string; to?: string }

export function PlannerPage() {
  const { t } = useTranslation()
  const { name, distance } = useFormat()
  const [params, setParams] = useSearchParams()
  const navigate = useNavigate()
  const openedDirectly = useLocation().key === 'default'
  const { data: all, isPending, isError, error, refetch } = useStations()
  const { data: lines } = useLines()

  const pref = Preference.catch('FASTEST').parse(params.get('opt'))
  const fromId = params.get('from')
  const toId = params.get('to')
  const isTrip = params.has('go') && !!fromId && !!toId
  const find = (id: string | null) => all?.find((s) => s.id === id) ?? null
  const from = find(fromId)
  const to = find(toId)

  const planQuery = usePlan(
    isTrip ? { originStationId: fromId, destinationStationId: toId, optimization: pref } : null,
  )
  const plan = isTrip ? planQuery.data : undefined

  const [errors, setErrors] = useState<Errors>({})
  const [picking, setPicking] = useState(false)
  const [mapOpen, setMapOpen] = useState(false)
  const [point, setPoint] = useState<{ lat: number; lon: number } | null>(null)
  const [locating, setLocating] = useState<'idle' | 'busy' | 'denied' | 'failed'>('idle')
  const nearby = useMutation({ mutationFn: (p: { lat: number; lon: number }) => api.nearby(p.lat, p.lon) })
  const result = useRef<HTMLHeadingElement>(null)
  const panel = useRef<HTMLDivElement>(null)

  // The map is hidden, not just covered, on small screens, so only mount it when shown.
  const wide = useWide()

  useEffect(() => {
    if (!plan) return
    panel.current?.scrollTo?.({ top: 0 })
    result.current?.focus({ preventScroll: true })
  }, [plan])

  /** Editing drops "go", so a new search is sent only when the user asks for one. */
  const edit = (changes: Record<string, string | null>) => {
    setErrors({})
    setParams(
      (p) => {
        const next = new URLSearchParams(p)
        next.delete('go')
        for (const [k, v] of Object.entries(changes)) {
          if (v) next.set(k, v)
          else next.delete(k)
        }
        return next
      },
      { replace: true },
    )
  }
  /** A trip opened from a shared link has no earlier screen, so go to its form instead. */
  const back = () => (openedDirectly ? edit({}) : void navigate(-1))
  const submit = (e: FormEvent) => {
    e.preventDefault()
    const next: Errors = {}
    if (!from) next.from = t('planner.missing')
    if (!to) next.to = t('planner.missing')
    if (from && from === to) next.to = t('planner.same')
    setErrors(next)
    if (next.from || next.to) return
    setParams({ from: from!.id, to: to!.id, opt: pref, go: '1' })
    window.scrollTo({ top: 0 })
  }
  const locate = (p: { lat: number; lon: number }) => {
    setPoint(p)
    setPicking(false)
    setMapOpen(false)
    setLocating('idle')
    nearby.mutate(p)
  }
  const findMe = async () => {
    setLocating('busy')
    const position = await currentPosition()
    if (typeof position === 'string') setLocating(position)
    else locate(position)
  }
  const start = (s: Station) => {
    edit({ from: s.id })
    nearby.reset()
  }

  const map = useMemo(
    () => (
      <Suspense fallback={<div className="grid h-full place-items-center text-muted">{t('map.loading')}</div>}>
        <NetworkMap lines={lines ?? []} plan={plan} point={point} picking={picking} onPick={locate} />
      </Suspense>
    ),
    // eslint-disable-next-line react-hooks/exhaustive-deps
    [lines, plan, point, picking, t],
  )

  return (
    <div className="grow lg:grid lg:grid-cols-[440px_1fr]">
      <div ref={panel} className="border-soft bg-surface px-4 py-6 md:px-6 lg:h-[calc(100dvh-97px)] lg:overflow-y-auto lg:border-e">
        {isTrip && from && to ? (
          <>
            <Button kind="quiet" className="-ms-3 -mt-3 mb-1" onClick={back}>
              <ArrowLeft size={19} className="rtl:-scale-x-100" aria-hidden /> {t('planner.back')}
            </Button>
            <div className="mb-5 flex items-start justify-between gap-3">
              <h1 ref={result} tabIndex={-1} className="outline-none">
                {t('planner.trip', { from: name(from), to: name(to) })}
              </h1>
              <Button kind="secondary" className="shrink-0 whitespace-nowrap" onClick={() => edit({})}>
                <Pencil size={17} aria-hidden /> {t('planner.edit')}
              </Button>
            </div>
          </>
        ) : (
          <>
            <h1>{t('planner.title')}</h1>
            {isError && <div className="mt-4"><Failure error={error} retry={() => void refetch()} /></div>}
            <form onSubmit={submit} noValidate className="mt-5 grid gap-4">
              <div className="relative rounded-panel border border-strong focus-within:border-action focus-within:ring-2 focus-within:ring-action">
                <span aria-hidden className="absolute start-[21px] top-10 bottom-10 w-1 bg-soft" />
                <Field dot="start">
                  <StationCombobox label={t('planner.from')} value={from} onChange={(s) => edit({ from: s?.id ?? null })} error={errors.from} />
                </Field>
                <hr className="ms-12 me-16 border-soft" />
                <Field dot="end">
                  <StationCombobox label={t('planner.to')} value={to} onChange={(s) => edit({ to: s?.id ?? null })} error={errors.to} />
                </Field>
                <button
                  type="button"
                  aria-label={t('planner.swap')}
                  onClick={() => edit({ from: toId, to: fromId })}
                  className="absolute end-2.5 top-1/2 grid size-11 -translate-y-1/2 place-items-center rounded-control border border-strong bg-surface hover:border-action hover:text-action"
                >
                  <ArrowUpDown size={19} />
                </button>
              </div>

              <div className="flex flex-wrap gap-2">
                <Button kind="secondary" onClick={() => void findMe()} disabled={locating === 'busy'}>
                  <LocateFixed size={18} aria-hidden /> {t(locating === 'busy' ? 'location.locating' : 'location.use')}
                </Button>
                <Button
                  kind="secondary"
                  aria-pressed={picking}
                  onClick={() => {
                    setPicking(!picking)
                    setMapOpen(!picking)
                  }}
                >
                  <MapPin size={18} aria-hidden /> {t(picking ? 'location.cancel' : 'location.pick')}
                </Button>
              </div>
              {picking && <Notice>{t('location.picking')}</Notice>}
              {(locating === 'denied' || locating === 'failed') && <Notice kind="warning">{t(`location.${locating}`)}</Notice>}
              {!wide && mapOpen && <div className="h-80 overflow-hidden rounded-panel border border-strong">{map}</div>}

              {nearby.isPending && <Loading />}
              {nearby.isError && <Failure error={nearby.error} retry={() => point && nearby.mutate(point)} />}
              {nearby.data && (
                <section className="reveal">
                  <h2 className="text-lg">{t('location.nearest')}</h2>
                  <p className="text-sm text-muted">{t(nearby.data[0]?.distanceM > FAR_M ? 'location.far' : 'location.straight')}</p>
                  <ul className="mt-2 divide-y divide-soft border-y border-soft">
                    {nearby.data.map((s) => (
                      <li key={s.id}>
                        <button
                          type="button"
                          onClick={() => start(s)}
                          aria-label={`${t('location.use_station', { name: name(s) })}, ${distance(s.distanceM)}`}
                          className="flex min-h-14 w-full items-center gap-3 px-1 text-start hover:bg-accent-bg"
                        >
                          <span className="flex gap-1">{s.lines.map((l) => <LineBadge key={l.id} line={l} size="sm" />)}</span>
                          <span className="grow font-medium">{name(s)}</span>
                          <span className="tabular text-muted">{distance(s.distanceM)}</span>
                        </button>
                      </li>
                    ))}
                  </ul>
                </section>
              )}

              <fieldset>
                <legend className="mb-2 text-sm font-medium text-muted">{t('planner.preference')}</legend>
                <div className="grid grid-cols-3 overflow-hidden rounded-control border border-strong">
                  {Preference.options.map((p) => (
                    <label
                      key={p}
                      className="relative grid min-h-[52px] cursor-pointer place-items-center border-e border-strong px-2 text-center text-[15px] leading-5 font-medium last:border-e-0 hover:text-action has-checked:bg-accent-bg has-checked:font-bold has-checked:text-accent has-checked:shadow-[inset_0_-4px_0_var(--accent)] has-focus-visible:outline-3 has-focus-visible:-outline-offset-3 has-focus-visible:outline-action"
                    >
                      <input type="radio" name="opt" value={p} checked={pref === p} onChange={() => edit({ opt: p })} className="absolute opacity-0" />
                      {t(`pref.${p}`)}
                    </label>
                  ))}
                </div>
              </fieldset>
              <Button type="submit" disabled={isPending} className="w-full text-lg">
                {t('planner.submit')}
              </Button>
            </form>
          </>
        )}

        {isTrip && planQuery.isPending && <Loading label={t('planner.finding')} />}
        {isTrip && planQuery.isError && <Failure error={planQuery.error} retry={() => void planQuery.refetch()} />}
        {plan && (
          <div className="reveal grid gap-6">
            <JourneySummary plan={plan} />
            <RouteStrip legs={plan.legs} />
            <FareTicket fare={plan.fare} />
            {from && to && (
              <SaveRouteButton routeId={plan.routeId ?? null} name={t('planner.trip', { from: name(from), to: name(to) })} />
            )}
            {!wide && (
              <>
                <Button kind="secondary" aria-expanded={mapOpen} onClick={() => setMapOpen(!mapOpen)}>
                  <MapIcon size={18} aria-hidden /> {t(mapOpen ? 'route.hideMap' : 'route.viewMap')}
                </Button>
                {mapOpen && <div className="h-96 overflow-hidden rounded-panel border border-strong">{map}</div>}
              </>
            )}
          </div>
        )}
      </div>
      {wide && <div className="sticky top-0 h-[calc(100dvh-97px)]">{map}</div>}
    </div>
  )
}

const Field = ({ dot, children }: { dot: 'start' | 'end'; children: React.ReactNode }) => (
  <div className="relative flex items-center gap-3 py-3 ps-3.5 pe-16">
    <span
      aria-hidden
      className={`z-10 size-[18px] shrink-0 rounded-full border-[4px] bg-surface ${dot === 'start' ? 'border-action' : 'border-accent'}`}
    />
    {children}
  </div>
)

function useWide() {
  const [wide, setWide] = useState(() => matchMedia('(min-width: 1024px)').matches)
  useEffect(() => {
    const m = matchMedia('(min-width: 1024px)')
    const f = () => setWide(m.matches)
    m.addEventListener('change', f)
    return () => m.removeEventListener('change', f)
  }, [])
  return wide
}
