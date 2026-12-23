import { ChevronRight } from 'lucide-react'
import { useTranslation } from 'react-i18next'
import { Link } from 'react-router'
import { useLines } from '../../shared/api/queries'
import { useFormat } from '../../shared/lib/format'
import { Failure, LineBadge, Loading, Page, StatusLabel } from '../../shared/ui'

export default function LinesPage() {
  const { t } = useTranslation()
  const { name } = useFormat()
  const { data, isPending, error, refetch } = useLines()
  return (
    <Page title={t('lines.title')}>
      {isPending && <Loading />}
      {error && <Failure error={error} retry={() => void refetch()} />}
      <ul className="grid gap-3">
        {data?.map((l) => {
          const first = l.services[0]
          const count = new Set(l.services.flat().map((s) => s.id)).size
          const body = (
            <>
              <LineBadge line={l} size="lg" />
              <span className="min-w-0 grow">
                <span className="block text-xl font-bold">{name(l)}</span>
                <span className="block text-muted">
                  {first ? t('lines.between', { a: name(first[0]), b: name(first[first.length - 1]) }) : t('lines.planned')}
                </span>
              </span>
              {first ? (
                <>
                  <span className="hidden text-muted sm:block">{t('lines.count', { count })}</span>
                  <ChevronRight className="shrink-0 rtl:-scale-x-100" aria-hidden />
                </>
              ) : (
                <StatusLabel status={l.status} />
              )}
            </>
          )
          const look = 'relative flex min-h-20 items-center gap-4 overflow-hidden rounded-panel border bg-surface px-5 py-3'
          return (
            <li key={l.id}>
              {first ? (
                <Link to={`/lines/${l.id}`} className={`${look} border-soft hover:border-action`}>{body}</Link>
              ) : (
                <div className={`${look} flex-wrap border-dashed border-strong`}>{body}</div>
              )}
            </li>
          )
        })}
      </ul>
    </Page>
  )
}
