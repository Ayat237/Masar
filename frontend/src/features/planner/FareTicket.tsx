import { useTranslation } from 'react-i18next'
import type { Fare } from '../../shared/api/schemas'
import { useFormat } from '../../shared/lib/format'

export function FareTicket({ fare }: { fare: Fare }) {
  const { t } = useTranslation()
  const { price } = useFormat()
  const notch = 'absolute top-0 size-5 -translate-y-1/2 rounded-full border border-strong bg-surface'
  return (
    <section aria-label={t('fare.title')} className="overflow-hidden rounded-panel border border-strong bg-ground">
      <div className="px-5 pt-4 pb-5">
        <h3 className="font-medium text-muted">{t('fare.title')}</h3>
        <dl className="mt-1 grid gap-1">
          {fare.legs.map((l) => (
            <div key={l.mode} className="flex justify-between gap-4">
              <dt>{t(`fare.${l.mode}`)}</dt>
              <dd className="tabular font-medium">{price(l.price)}</dd>
            </div>
          ))}
        </dl>
      </div>
      <div className="relative border-t-2 border-dashed border-strong px-5 pt-4 pb-4">
        <span aria-hidden className={`${notch} -start-2.5`} />
        <span aria-hidden className={`${notch} -end-2.5`} />
        <p className="flex flex-wrap items-baseline justify-between gap-x-4">
          <span className="font-medium">{t('fare.total')}</span>
          <span className={`tabular font-bold ${fare.total === null ? 'text-xl' : 'text-[32px] leading-10'}`}>{price(fare.total)}</span>
        </p>
        <p className="mt-1 text-sm text-muted">
          {t('fare.note')}. {fare.legs.length > 1 && t('fare.two')}
        </p>
      </div>
    </section>
  )
}
