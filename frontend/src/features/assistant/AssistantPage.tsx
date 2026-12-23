import { Check, Send } from 'lucide-react'
import { useEffect, useRef, useState, type FormEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { Link } from 'react-router'
import { api } from '../../shared/api/client'
import type { RoutePlan, Station } from '../../shared/api/schemas'
import { useFormat } from '../../shared/lib/format'
import { Button, buttonStyles, Failure, Notice } from '../../shared/ui'
import { FareTicket } from '../planner/FareTicket'
import { JourneySummary } from '../planner/JourneySummary'
import { RouteStrip } from '../planner/RouteStrip'
import { QuotaNotice } from './QuotaNotice'

type Reply =
  | { kind: 'route'; plan: RoutePlan }
  | { kind: 'lines'; station: Station }
  | { kind: 'quota' }
  | { kind: 'unknown' }
  | { kind: 'error'; error: unknown }
type Turn = { question: string; reply?: Reply }

/** Scripted replies so the design can be reviewed before Gemini is connected. */
async function script(question: string, examples: string[]): Promise<Reply> {
  try {
    if (question === examples[0])
      return {
        kind: 'route',
        plan: await api.plan({ originStationId: 'SADAT', destinationStationId: 'ABBASSIA', optimization: 'FEWEST_TRANSFERS' }),
      }
    if (question === examples[1]) return { kind: 'lines', station: await api.station('ATTABA') }
    return { kind: question === examples[2] ? 'quota' : 'unknown' }
  } catch (error) {
    return { kind: 'error', error }
  }
}

export default function AssistantPage() {
  const { t } = useTranslation()
  const [turns, setTurns] = useState<Turn[]>([])
  const [text, setText] = useState('')
  const latest = useRef<HTMLElement>(null)
  const examples = [t('assistant.q1'), t('assistant.q2'), t('assistant.q3')]
  const last = turns[turns.length - 1]
  const busy = !!last && !last.reply
  const exhausted = last?.reply?.kind === 'quota'

  useEffect(() => {
    if (turns.length) latest.current?.scrollIntoView({ block: 'start' })
  }, [turns])

  const ask = async (question: string) => {
    if (busy || !question.trim()) return
    setText('')
    setTurns((x) => [...x, { question }])
    const reply = await script(question, examples)
    setTurns((x) => x.map((turn, i) => (i === x.length - 1 ? { ...turn, reply } : turn)))
  }
  return (
    <div className="mx-auto flex w-full max-w-2xl grow flex-col px-4 pt-8 md:px-6">
      <h1>{t('assistant.title')}</h1>
      <p className="mb-4 text-muted">{t('assistant.intro')}</p>
      <Notice kind="warning">{t('assistant.preview')}</Notice>

      <div aria-live="polite" className="mt-6 grid gap-8 pb-6">
        {turns.map((turn, i) => (
          <article key={i} ref={i === turns.length - 1 ? latest : undefined} className="grid scroll-mt-4 gap-4">
            <p dir="auto" className="ms-auto max-w-[85%] rounded-panel rounded-ee-none bg-action px-4 py-3 text-on-action">
              <span className="sr-only">{t('assistant.you')}: </span>
              {turn.question}
            </p>
            {turn.reply ? <Answer reply={turn.reply} /> : <p className="animate-pulse text-muted">{t('assistant.working')}</p>}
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
            placeholder={t('assistant.ask')}
            disabled={exhausted}
            className="h-[52px] min-w-0 grow rounded-control border border-strong bg-surface px-4 placeholder:text-muted disabled:opacity-60"
          />
          <Button type="submit" disabled={busy || exhausted} aria-label={t('assistant.send')}>
            <Send size={20} className="rtl:-scale-x-100" />
          </Button>
        </form>
      </div>
    </div>
  )
}

function Answer({ reply }: { reply: Reply }) {
  const { t } = useTranslation()
  const { lang, name } = useFormat()
  if (reply.kind === 'quota') return <QuotaNotice />
  if (reply.kind === 'error') return <Failure error={reply.error} />
  if (reply.kind === 'unknown') return <p>{t('assistant.aUnknown')}</p>
  const sources =
    reply.kind === 'route'
      ? [...new Map(reply.plan.legs.map((l) => [l.line.id, { to: `/lines/${l.line.id}`, label: name(l.line) }])).values()]
      : [{ to: `/stations/${reply.station.id}`, label: name(reply.station) }]
  return (
    <div className="reveal grid gap-4">
      {reply.kind === 'lines' ? (
        <p>
          {t('assistant.aLines', {
            station: name(reply.station),
            lines: new Intl.ListFormat(lang).format(reply.station.lines.map(name)),
          })}
        </p>
      ) : (
        <>
          <p className="flex items-center gap-2 text-[15px] text-muted">
            <Check size={18} className="text-accent" aria-hidden /> {t('assistant.done')}
          </p>
          <p>{t('assistant.aRoute')}</p>
          <div className="grid gap-5 rounded-panel border border-soft bg-surface p-5">
            <JourneySummary plan={reply.plan} />
            <RouteStrip legs={reply.plan.legs} />
            <FareTicket fare={reply.plan.fare} />
            <Link
              className={buttonStyles.secondary}
              to={`/?from=${reply.plan.legs[0].stops[0].id}&to=${reply.plan.legs.at(-1)!.stops.at(-1)!.id}&opt=${reply.plan.requestedPreference}`}
            >
              {t('assistant.open')}
            </Link>
          </div>
        </>
      )}
      <details className="border-t border-soft pt-2">
        <summary className="min-h-11 content-center font-medium text-action">{t('assistant.sources')} ({sources.length})</summary>
        <ul className="grid gap-1 pb-2">
          {sources.map((s) => (
            <li key={s.to}><Link to={s.to} className="underline underline-offset-4 hover:text-action">{s.label}</Link></li>
          ))}
        </ul>
      </details>
    </div>
  )
}
