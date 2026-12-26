import { useMutation } from '@tanstack/react-query'
import { LocateFixed } from 'lucide-react'
import { useTranslation } from 'react-i18next'
import { Link } from 'react-router'
import { api } from '../../shared/api/client'
import type { AssistantReply, NearbyStation } from '../../shared/api/schemas'
import { useFormat } from '../../shared/lib/format'
import { currentPosition, FAR_M } from '../../shared/lib/location'
import { Button, buttonStyles, Failure, Notice } from '../../shared/ui'
import { PlaceList } from './PlaceList'

type Props = {
  reply: AssistantReply
  /** Only the latest question can still be answered. */
  open: boolean
  onLocated: (station: NearbyStation) => void
}

/** Asks where a trip starts. The visitor can share their location or write a station. */
export function AskOrigin({ reply, open, onLocated }: Props) {
  const { t } = useTranslation()
  const { name, distance } = useFormat()
  const goal = reply.stations[0]
  const locate = useMutation({
    mutationFn: async () => {
      const position = await currentPosition()
      return typeof position === 'string' ? position : (await api.nearby(position.lat, position.lon))[0]
    },
    onSuccess: (found) => {
      if (typeof found === 'object' && found.id !== goal.id) onLocated(found)
    },
  })
  const found = locate.data

  return (
    <div className="grid gap-4">
      <p>{t('assistant.askOrigin', { goal: name(reply.places[0] ?? goal) })}</p>
      {open && (
        <div className="grid gap-2">
          <div className="flex flex-wrap gap-2">
            <Button onClick={() => locate.mutate()} disabled={locate.isPending}>
              <LocateFixed size={18} aria-hidden /> {t(locate.isPending ? 'location.locating' : 'assistant.locate')}
            </Button>
            <Link className={buttonStyles.secondary} to={`/?to=${goal.id}`}>{t('assistant.open')}</Link>
          </div>
          <p className="text-sm text-muted">{t('assistant.privacy')}</p>
        </div>
      )}
      {locate.isError && <Failure error={locate.error} retry={open ? () => locate.mutate() : undefined} />}
      {(found === 'denied' || found === 'failed') && <Notice kind="warning">{t(`assistant.${found}`)}</Notice>}
      {typeof found === 'object' && (
        <p>
          {t('assistant.nearYou', { station: name(found), distance: distance(found.distanceM) })}{' '}
          {found.distanceM > FAR_M && t('assistant.far')} {found.id === goal.id && t('assistant.atGoal')}
        </p>
      )}
      {reply.places.length > 0 && <PlaceList places={reply.places} />}
    </div>
  )
}
