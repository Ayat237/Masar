import { useTranslation } from 'react-i18next'
import { Link } from 'react-router'
import { buttonStyles } from '../../shared/ui'

export function QuotaNotice() {
  const { t } = useTranslation()
  return (
    <section className="rounded-panel border border-strong bg-surface p-5">
      <h2>{t('assistant.quotaTitle')}</h2>
      <p className="mt-1 text-muted">{t('assistant.quotaBody')}</p>
      <div className="mt-4 flex flex-wrap gap-3">
        <Link to="/" className={buttonStyles.primary}>{t('assistant.quotaPlan')}</Link>
        <Link to="/stations" className={`${buttonStyles.secondary} min-h-[52px]`}>{t('assistant.quotaStations')}</Link>
      </div>
    </section>
  )
}
