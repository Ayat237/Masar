import { BookmarkPlus } from 'lucide-react'
import { useTranslation } from 'react-i18next'
import { useMySavedRoutes, useSaveRoute } from '../../shared/api/me-queries'
import { useAuth } from '../../shared/auth/AuthContext'
import { Button } from '../../shared/ui'

export function SaveRouteButton({ routeId, name }: { routeId: string | null; name?: string }) {
  const { t } = useTranslation()
  const { user } = useAuth()
  const save = useSaveRoute()
  const { data } = useMySavedRoutes()

  if (!user || !routeId) return null
  const already = (data ?? []).some((r) => r.routeId === routeId)

  return (
    <Button
      kind="secondary"
      onClick={() => save.mutate({ routeId, name })}
      disabled={save.isPending || already || save.isSuccess}
    >
      <BookmarkPlus size={18} aria-hidden />
      {already || save.isSuccess ? t('me.saved') : t('me.saveRoute')}
    </Button>
  )
}
