import { useTranslation } from 'react-i18next'
import { Link, useParams } from 'react-router'
import { NotFound } from '../../app/NotFound'
import { useLines } from '../../shared/api/queries'
import type { Station } from '../../shared/api/schemas'
import { useFormat } from '../../shared/lib/format'
import { Failure, LineBadge, Loading, StatusLabel } from '../../shared/ui'
import { LineStrip } from '../planner/RouteStrip'
import { splitServices } from './split'

export default function LinePage() {
  const { t } = useTranslation()
  const { name } = useFormat()
  const { lineId } = useParams()
  const { data, isPending, error, refetch } = useLines()
  const line = data?.find((l) => l.id === lineId)
  if (isPending || error)
    return <div className="mx-auto w-full max-w-4xl p-6">{isPending ? <Loading /> : <Failure error={error} retry={() => void refetch()} />}</div>
  if (!line) return <NotFound />
  const { trunk, branches } = splitServices(line.services)
  const link = (s: Station) => (
    <Link to={`/stations/${s.id}`} className="font-medium hover:text-action hover:underline">{name(s)}</Link>
  )
  return (
    <div className="mx-auto w-full max-w-4xl px-4 py-8 md:px-6">
      <div className="mb-8 flex flex-wrap items-center gap-4">
        <LineBadge line={line} size="lg" />
        <h1>{name(line)}</h1>
        <StatusLabel status={line.status} />
      </div>
      <LineStrip stations={trunk} color={line.color} renderName={link} />
      {branches.length > 0 && (
        <div className="mt-6 grid gap-8 sm:grid-cols-2">
          {branches.map((b) => (
            <section key={b[b.length - 1].id}>
              <h2 className="mb-3">{t('lines.branch', { name: name(b[b.length - 1]) })}</h2>
              <LineStrip stations={b} color={line.color} renderName={link} />
            </section>
          ))}
        </div>
      )}
    </div>
  )
}
