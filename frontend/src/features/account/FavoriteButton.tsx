import { Heart } from 'lucide-react'
import { useTranslation } from 'react-i18next'
import { useAddFavorite, useMyFavorites, useRemoveFavorite } from '../../shared/api/me-queries'
import { useAuth } from '../../shared/auth/AuthContext'
import { Button } from '../../shared/ui'

export function FavoriteButton({ stationId }: { stationId: string }) {
  const { t } = useTranslation()
  const { user } = useAuth()
  const { data } = useMyFavorites()
  const add = useAddFavorite()
  const remove = useRemoveFavorite()

  if (!user) return null
  const isFav = (data ?? []).some((s) => s.id === stationId)
  const busy = add.isPending || remove.isPending
  const toggle = () => (isFav ? remove.mutate(stationId) : add.mutate(stationId))

  return (
    <Button
      kind="secondary"
      className="min-h-[52px]"
      onClick={toggle}
      aria-pressed={isFav}
      disabled={busy}
    >
      <Heart size={18} aria-hidden fill={isFav ? 'currentColor' : 'none'} />
      {t(isFav ? 'me.unfavorite' : 'me.favorite')}
    </Button>
  )
}
