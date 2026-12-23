import { useTranslation } from 'react-i18next'
import { useLines } from '../../shared/api/queries'
import { Status, type Station } from '../../shared/api/schemas'
import { useFormat } from '../../shared/lib/format'
import { Button, LineBadge, Notice, Page, StationSign, StatusLabel } from '../../shared/ui'
import { FareTicket } from '../planner/FareTicket'
import { LineStrip } from '../planner/RouteStrip'
import { QuotaNotice } from '../assistant/QuotaNotice'

// Team reference page, English only. Not part of the public navigation at launch.
const swatches = [
  ['Ground', 'bg-ground', 'Page background'],
  ['Surface', 'bg-surface', 'Panels and forms'],
  ['Ink', 'bg-ink', 'Main text'],
  ['Muted', 'bg-muted', 'Secondary text'],
  ['Action', 'bg-action', 'Buttons, links, focus'],
  ['Accent', 'bg-accent', 'Selected, open, success'],
  ['Accent light', 'bg-accent-bg', 'Selected background'],
  ['Warning', 'bg-warning', 'Planned, uncertain'],
  ['Danger', 'bg-danger', 'Errors, closures'],
]

const Section = ({ title, children }: { title: string; children: React.ReactNode }) => (
  <section className="border-t border-soft py-8">
    <h2 className="mb-4">{title}</h2>
    {children}
  </section>
)

export default function DesignPage() {
  const { t } = useTranslation()
  const { name } = useFormat()
  const { data: lines } = useLines()
  const l2 = lines?.find((l) => l.id === 'L2')
  // Invented statuses, only to show how each state is drawn.
  const demo: Station[] = (l2?.services[0] ?? []).slice(8, 13).map((s, i) => ({ ...s, status: i === 1 ? 'CLOSED' : i === 3 ? 'PLANNED' : 'OPEN' }))
  return (
    <Page title="Design reference" intro="Every colour, type size and state in one place. Use the header buttons to check Arabic and the dark theme.">
      <Section title="Colours">
        <ul className="grid grid-cols-2 gap-4 sm:grid-cols-3">
          {swatches.map(([label, bg, use]) => (
            <li key={label}>
              <div className={`h-20 rounded-control border border-strong ${bg}`} />
              <p className="mt-2 font-bold">{label}</p>
              <p className="text-sm text-muted">{use}</p>
            </li>
          ))}
        </ul>
      </Section>
      <Section title="Line colours (data, not theme)">
        <ul className="flex flex-wrap gap-x-6 gap-y-3">
          {lines?.map((l) => (
            <li key={l.id} className="flex items-center gap-2.5"><LineBadge line={l} /> {name(l)}</li>
          ))}
        </ul>
      </Section>
      <Section title="Type">
        <div className="grid gap-4">
          <h1>{t('planner.title')}</h1>
          {l2 && <StationSign station={l2.services[0][8]} />}
          <p>{t('assistant.quotaBody')}</p>
          <p className="text-sm text-muted">{t('location.straight')}</p>
        </div>
      </Section>
      <Section title="Buttons">
        <div className="flex flex-wrap items-center gap-3">
          <Button>{t('planner.submit')}</Button>
          <Button kind="secondary">{t('planner.edit')}</Button>
          <Button kind="quiet">{t('location.cancel')}</Button>
          <Button disabled>{t('planner.submit')}</Button>
        </div>
      </Section>
      <Section title="Status and messages">
        <div className="mb-4 flex flex-wrap gap-2">{Status.options.map((s) => <StatusLabel key={s} status={s} />)}</div>
        <div className="grid gap-3">
          <Notice>{t('location.picking')}</Notice>
          <Notice kind="warning">{t('route.fallback')}</Notice>
          <Notice kind="danger">{t('error.NO_ROUTE')}</Notice>
        </div>
      </Section>
      <Section title="Closed and planned stations (invented example)">
        {l2 && <LineStrip stations={demo} color={l2.color} renderName={(s) => <span className="font-medium">{name(s)}</span>} />}
      </Section>
      <Section title="Tickets">
        <div className="grid gap-4 rounded-panel bg-surface p-5 sm:grid-cols-2">
          <FareTicket fare={{ currency: 'EGP', total: 30, legs: [{ mode: 'METRO', stationsCounted: 8, price: 10 }, { mode: 'MONORAIL', stationsCounted: 4, price: 20 }] }} />
          <FareTicket fare={{ currency: 'EGP', total: null, legs: [{ mode: 'METRO', stationsCounted: 8, price: null }] }} />
        </div>
      </Section>
      <Section title="Assistant limit reached"><QuotaNotice /></Section>
    </Page>
  )
}
