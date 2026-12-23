import { useTranslation } from 'react-i18next'
import { useFares } from '../../shared/api/queries'
import { useFormat } from '../../shared/lib/format'
import { Failure, Loading, Page } from '../../shared/ui'

export default function FaresPage() {
  const { t } = useTranslation()
  const { price, date } = useFormat()
  const { data, isPending, error, refetch } = useFares()
  return (
    <Page title={t('fares.title')} intro={`${t('fare.note')}. ${t('fare.two')}`}>
      {isPending && <Loading />}
      {error && <Failure error={error} retry={() => void refetch()} />}
      <div className="grid gap-6 md:grid-cols-2">
        {data?.map((f) => (
          <section key={f.mode} className="rounded-panel border border-soft bg-surface p-5">
            <h2>{t(`fare.${f.mode}`)}</h2>
            <p className="text-sm text-muted">{t('fares.since', { date: date(f.effectiveFrom) })}</p>
            <table className="mt-3 w-full">
              <thead className="text-sm text-muted">
                <tr>
                  <th className="py-2 text-start font-medium">{t('fares.stations')}</th>
                  <th className="py-2 text-end font-medium">{t('fares.price')}</th>
                </tr>
              </thead>
              <tbody>
                {f.bands.map((b) => (
                  <tr key={b.maxStations} className="border-t border-soft">
                    <td className="py-3">{t('fares.upTo', { count: b.maxStations })}</td>
                    <td className="tabular py-3 text-end text-xl font-bold">{price(b.priceEgp)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </section>
        ))}
      </div>
    </Page>
  )
}
