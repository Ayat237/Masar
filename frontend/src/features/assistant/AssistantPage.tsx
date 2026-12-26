import { Check, Send } from 'lucide-react'
import { useEffect, useRef, useState, type FormEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { Link } from 'react-router'
import { api, ApiError, type GoingTo } from '../../shared/api/client'
import type { AssistantReply } from '../../shared/api/schemas'
import { useFormat } from '../../shared/lib/format'
import { Button, buttonStyles, Failure, Notice } from '../../shared/ui'
import { FareTicket } from '../planner/FareTicket'
import { JourneySummary } from '../planner/JourneySummary'
import { RouteStrip } from '../planner/RouteStrip'
import { AskOrigin } from './AskOrigin'
import { AskWhich } from './AskWhich'
import { PlaceList } from './PlaceList'
import { QuotaNotice } from './QuotaNotice'

type Turn = { question: string; goingTo?: GoingTo; reply?: AssistantReply; error?: unknown }

export default function AssistantPage() {
  const { t } = useTranslation()
  const { name } = useFormat()
  const [turns, setTurns] = useState<Turn[]>([])
  const [text, setText] = useState('')
  const latest = useRef<HTMLElement>(null)
  const examples = [t('assistant.q1'), t('assistant.q2'), t('assistant.q3')]
  const last = turns[turns.length - 1]
  const busy = !!last && !last.reply && !last.error
  // The assistant remembers nothing, so an answer to its question goes together with what it asked about.
  const answered = turns.findLast((turn) => turn.reply)
  const asked = answered?.reply?.kind
  const goingTo = asked === 'ASK_ORIGIN' ? goal(answered!.reply!) : asked === 'ASK_WHICH' ? answered!.goingTo : undefined
  const unclearQuestion = asked === 'ASK_WHICH' ? answered!.question : undefined

  useEffect(() => {
    if (turns.length) latest.current?.scrollIntoView({ block: 'start' })
  }, [turns])

  const ask = async (question: string) => {
    if (busy || !question.trim()) return
    setText('')
    // Asking a failed question again replaces the failure.
    setTurns((x) => [...(x.at(-1)?.error && x.at(-1)?.question === question ? x.slice(0, -1) : x), { question, goingTo }])
    const result = await api.ask(question, goingTo, unclearQuestion).then((reply) => ({ reply }), (error: unknown) => ({ error }))
    setTurns((x) => x.map((turn, i) => (i === x.length - 1 ? { ...turn, ...result } : turn)))
  }
  return (
    <div className="mx-auto flex w-full max-w-2xl grow flex-col px-4 pt-8 md:px-6">
      <h1>{t('assistant.title')}</h1>
      <p className="mb-4 text-muted">{t('assistant.intro')}</p>

      <div aria-live="polite" className="mt-6 grid gap-8 pb-6">
        {turns.map((turn, i) => (
          <article key={i} ref={i === turns.length - 1 ? latest : undefined} className="grid scroll-mt-4 gap-4">
            <p dir="auto" className="ms-auto max-w-[85%] rounded-panel rounded-ee-none bg-action px-4 py-3 text-on-action">
              <span className="sr-only">{t('assistant.you')}: </span>
              {turn.question}
            </p>
            {turn.reply?.kind === 'ASK_ORIGIN' ? (
              <AskOrigin
                reply={turn.reply}
                open={i === turns.length - 1}
                onLocated={(station) => void ask(t('assistant.iAmNear', { station: name(station) }))}
              />
            ) : turn.reply?.kind === 'ASK_WHICH' ? (
              <AskWhich places={turn.reply.places} open={i === turns.length - 1} onChoose={(place) => void ask(place)} />
            ) : turn.reply ? (
              <Answer reply={turn.reply} />
            ) : turn.error instanceof ApiError && turn.error.code === 'AI_DAILY_LIMIT' ? (
              <QuotaNotice />
            ) : turn.error ? (
              <Failure error={turn.error} retry={i === turns.length - 1 ? () => void ask(turn.question) : undefined} />
            ) : (
              <p className="animate-pulse text-muted">{t('assistant.working')}</p>
            )}
          </article>
        ))}
      </div>

      <div className="sticky bottom-0 mt-auto border-t border-soft bg-ground py-4">
        <p className="mb-2 text-sm font-medium text-muted">{t('assistant.try')}</p>
        <div className="mb-3 flex flex-wrap gap-2">
          {examples.map((q) => (
            <Button key={q} kind="secondary" disabled={busy} onClick={() => void ask(q)} className="text-start text-[15px]">{q}</Button>
          ))}
        </div>
        <form
          onSubmit={(e: FormEvent) => {
            e.preventDefault()
            void ask(text)
          }}
          className="flex gap-2"
        >
          <input
            value={text}
            dir="auto"
            onChange={(e) => setText(e.target.value)}
            aria-label={t('assistant.ask')}
            placeholder={t(asked === 'ASK_ORIGIN' ? 'assistant.whereAreYou' : asked === 'ASK_WHICH' ? 'assistant.whichPlace' : 'assistant.ask')}
            maxLength={300}
            className="h-[52px] min-w-0 grow rounded-control border border-strong bg-surface px-4 placeholder:text-muted"
          />
          <Button type="submit" disabled={busy} aria-label={t('assistant.send')}>
            <Send size={20} className="rtl:-scale-x-100" />
          </Button>
        </form>
      </div>
    </div>
  )
}

const goal = (reply: AssistantReply): GoingTo => ({ stationId: reply.stations[0].id, placeId: reply.places[0]?.id })

function Answer({ reply }: { reply: AssistantReply }) {
  const { t } = useTranslation()
  const { name } = useFormat()
  const { route, places, stations } = reply
  if (reply.kind === 'UNKNOWN') return <p dir="auto">{reply.text ?? t('assistant.aUnknown')}</p>
  const all = [
    ...(route?.legs ?? []).map((l) => ({ to: `/lines/${l.line.id}`, label: name(l.line) })),
    ...stations.map((s) => ({ to: `/stations/${s.id}`, label: name(s) })),
    ...places.flatMap((p) => p.sources.map((s) => ({ to: s.url, label: s.title }))),
  ]
  // Two legs or two places can share a source.
  const sources = [...new Map(all.map((s) => [s.to, s])).values()]
  return (
    <div className="reveal grid gap-4">
      {reply.kind === 'PLACES' && <Notice kind="warning">{t('assistant.placesOnly')}</Notice>}
      {reply.text && <p dir="auto">{reply.text}</p>}
      {route && (
        <>
          <p className="flex items-center gap-2 text-[15px] text-muted">
            <Check size={18} className="text-accent" aria-hidden /> {t('assistant.done')}
          </p>
          <p>
            {t('assistant.aRoute')}{' '}
            {places[0] && t('assistant.aPlace', { station: name(places[0].station), place: name(places[0]) })}
          </p>
          <div className="grid gap-5 rounded-panel border border-soft bg-surface p-5">
            <JourneySummary plan={route} />
            <RouteStrip legs={route.legs} />
            <FareTicket fare={route.fare} />
            <Link
              className={buttonStyles.secondary}
              to={`/?from=${route.legs[0].stops[0].id}&to=${route.legs.at(-1)!.stops.at(-1)!.id}&opt=${route.requestedPreference}`}
            >
              {t('assistant.open')}
            </Link>
          </div>
        </>
      )}
      {places.length > 0 && <PlaceList places={places} />}
      {sources.length > 0 && (
        <details className="border-t border-soft pt-2">
          <summary className="min-h-11 content-center font-medium text-action">{t('assistant.sources')} ({sources.length})</summary>
          <ul className="grid gap-1 pb-2">
            {sources.map((s) => (
              <li key={s.to}>
                <Link to={s.to} dir="auto" className="underline underline-offset-4 hover:text-action" {...(s.to.startsWith('/') ? {} : { target: '_blank', rel: 'noreferrer' })}>
                  {s.label}
                </Link>
              </li>
            ))}
          </ul>
        </details>
      )}
    </div>
  )
}
