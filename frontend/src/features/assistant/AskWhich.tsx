import { useTranslation } from 'react-i18next'
import type { Place } from '../../shared/api/schemas'
import { useFormat } from '../../shared/lib/format'
import { Button } from '../../shared/ui'

type Props = {
  places: Place[]
  /** Only the latest question can still be answered. */
  open: boolean
  onChoose: (name: string) => void
}

/** Shown when a question says only "the museum". The visitor can press a name or write it. */
export function AskWhich({ places, open, onChoose }: Props) {
  const { t } = useTranslation()
  const { name } = useFormat()
  return (
    <div className="grid gap-4">
      <p>{t('assistant.askWhich')}</p>
      {open && (
        <ul aria-label={t('assistant.places')} className="flex flex-wrap gap-2">
          {places.map((p) => (
            <li key={p.id}>
              <Button kind="secondary" onClick={() => onChoose(name(p))} className="text-start">{name(p)}</Button>
            </li>
          ))}
        </ul>
      )}
    </div>
  )
}
