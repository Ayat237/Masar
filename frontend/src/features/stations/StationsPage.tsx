import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { Search } from 'lucide-react'
import { useDeferredValue, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Link } from 'react-router'
import { api } from '../../shared/api/client'
import { useFormat } from '../../shared/lib/format'
import { Failure, LineBadge, Loading, Page, StatusLabel } from '../../shared/ui'

export default function StationsPage() {
  const { t } = useTranslation()
  const { lang, name } = useFormat()
  const [text, setText] = useState('')
  const q = useDeferredValue(text.trim())
  const { data, isPending, error, refetch } = useQuery({
    queryKey: ['stations', 'search', q],
    queryFn: ({ signal }) => api.stations(q, signal),
    placeholderData: keepPreviousData,
  })
  return (
    <Page title={t('stations.title')}>
      <label className="relative block">
        <span className="sr-only">{t('stations.search')}</span>
        <Search size={20} aria-hidden className="absolute start-4 top-4 text-muted" />
        <input
          type="search"
          value={text}
          onChange={(e) => setText(e.target.value)}
          placeholder={t('stations.search')}
          className="h-[52px] w-full rounded-control border border-strong bg-surface ps-12 pe-4 text-lg placeholder:text-muted"
        />
      </label>
      <p role="status" className="mt-3 text-muted">
        {data && (data.length ? t('stations.results', { count: data.length }) : t('planner.noMatch', { q: text }))}
      </p>
      {isPending && <Loading />}
      {error && <Failure error={error} retry={() => void refetch()} />}
      <ul className="mt-2 grid gap-x-8 sm:grid-cols-2">
        {data?.map((s) => (
          <li key={s.id} className="border-b border-soft">
            <Link to={`/stations/${s.id}`} className="flex min-h-16 items-center gap-3 py-2 hover:text-action">
              <span className="min-w-0 grow">
                <span className="block font-bold">{name(s)}</span>
                <span lang={lang === 'ar' ? 'en' : 'ar'} className="block text-sm text-muted">{lang === 'ar' ? s.nameEn : s.nameAr}</span>
              </span>
              {s.status !== 'OPEN' && <StatusLabel status={s.status} />}
              {s.lines.map((l) => <LineBadge key={l.id} line={l} />)}
            </Link>
          </li>
        ))}
      </ul>
    </Page>
  )
}
