import { useTranslation } from 'react-i18next'
import { Link } from 'react-router'
import type { Place } from '../../shared/api/schemas'
import { useFormat } from '../../shared/lib/format'

export function PlaceList({ places }: { places: Place[] }) {
  const { t } = useTranslation()
  const { name, distance, date } = useFormat()
  return (
    <ul aria-label={t('assistant.places')} className={`grid gap-3 ${places.length > 1 ? 'sm:grid-cols-2' : ''}`}>
      {places.map((p) => (
        <li key={p.id} className="rounded-panel border border-soft bg-surface px-4 py-3">
          <p className="font-bold">{name(p)}</p>
          {p.visitorStatus && p.statusCheckedOn && (
            <p className="text-sm font-medium text-danger">{t('assistant.closed', { date: date(p.statusCheckedOn) })}</p>
          )}
          <Link to={`/stations/${p.station.id}`} className="inline-flex min-h-11 items-center text-[15px] underline underline-offset-4 hover:text-action">
            {t('assistant.station', { station: name(p.station), distance: distance(p.straightLineM) })}
          </Link>
        </li>
      ))}
    </ul>
  )
}
