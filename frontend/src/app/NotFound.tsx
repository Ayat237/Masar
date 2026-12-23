import { useTranslation } from 'react-i18next'
import { Link } from 'react-router'
import { buttonStyles, Page } from '../shared/ui'

export function NotFound() {
  const { t } = useTranslation()
  return (
    <Page title={t('error.NOT_FOUND')}>
      <Link to="/" className={buttonStyles.primary}>
        {t('assistant.quotaPlan')}
      </Link>
    </Page>
  )
}
