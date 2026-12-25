import { useTranslation } from 'react-i18next'
import type { RoutePlan } from '../../shared/api/schemas'
import { Notice } from '../../shared/ui'

export function JourneySummary({ plan }: { plan: RoutePlan }) {
  const { t } = useTranslation()
  const timed = plan.durationSec !== null && plan.estimateType !== 'TOPOLOGY_ONLY'
  return (
    <div className="grid gap-3">
      <div className="flex flex-wrap items-baseline gap-x-6 gap-y-1">
        {timed && (
          <p className="tabular text-[32px] leading-10 font-bold">
            {t('route.minutes', { count: Math.round(plan.durationSec! / 60) })}
          </p>
        )}
        <p className="text-xl font-bold">{t('route.stops', { count: plan.stopCount })}</p>
        <p className="text-xl font-bold">{t('route.changes', { count: plan.transferCount })}</p>
        <p className="text-muted">{timed ? t(`route.${plan.estimateType as 'ESTIMATED' | 'SCHEDULE_BASED'}`) : t('route.noTime')}</p>
      </div>
      {plan.requestedPreference !== plan.appliedPreference && (
        <Notice kind="warning">
          {t(plan.requestedPreference === 'FEWEST_TRANSFERS' ? 'route.fallbackChanges' : 'route.fallback')}
        </Notice>
      )}
    </div>
  )
}
