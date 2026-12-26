import { useQuery } from '@tanstack/react-query'
import { useTranslation } from 'react-i18next'
import { Link, useParams } from 'react-router'
import { api } from '../../shared/api/client'
import { FavoriteButton } from '../account/FavoriteButton'
import { useFormat } from '../../shared/lib/format'
import { buttonStyles, Failure, LineBadge, Loading, StationSign, StatusLabel } from '../../shared/ui'

export default function StationPage() {
  const { t } = useTranslation()
  const { name } = useFormat()
  const { stationId = '' } = useParams()
  const { data: s, isPending, error } = useQuery({ queryKey: ['station', stationId], queryFn: () => api.station(stationId), retry: false })
  return (
    <div className="mx-auto w-full max-w-4xl px-4 py-8 md:px-6">
      {isPending && <Loading />}
      {error && <Failure error={error} />}
      {s && (
        <>
          <div className="rounded-panel border border-soft bg-surface p-6">
            <h1><StationSign station={s} size="lg" /></h1>
            <div className="mt-3 flex flex-wrap gap-2">
              <StatusLabel status={s.status} />
              {s.lines.length > 1 && <span className="rounded-label bg-ground px-2 py-0.5 text-sm font-medium">{t('stations.interchange')}</span>}
            </div>
            <div className="mt-6 flex flex-wrap gap-3">
              <Link to={`/?from=${s.id}`} className={buttonStyles.primary}>{t('stations.from')}</Link>
              <Link to={`/?to=${s.id}`} className={`${buttonStyles.secondary} min-h-[52px]`}>{t('stations.to')}</Link>
              <FavoriteButton stationId={s.id} />
            </div>
          </div>
          <h2 className="mt-8 mb-2">{t('stations.on')}</h2>
          <ul>
            {s.lines.map((l) => (
              <li key={l.id} className="border-b border-soft">
                <Link to={`/lines/${l.id}`} className="flex min-h-14 items-center gap-3 font-medium hover:text-action">
                  <LineBadge line={l} /> {name(l)}
                </Link>
              </li>
            ))}
          </ul>
        </>
      )}
    </div>
  )
}
