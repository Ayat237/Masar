import { ChevronDown } from 'lucide-react'
import { Fragment, useId, useState, type ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import type { RouteLeg, Station } from '../../shared/api/schemas'
import { useFormat } from '../../shared/lib/format'
import { LineBadge, StationSign, StatusLabel } from '../../shared/ui'

/** Two lanes: each change of line moves the rail to the other lane, like the strip map above a train door. */
const LANES = [14, 38]
const lane = (leg: number) => LANES[leg % 2]
const RAIL = 6
const NODE_Y = 16

function Rail({ x, color, from = 0, to }: { x: number; color: string; from?: number; to?: number }) {
  return (
    <span
      aria-hidden
      className="absolute"
      style={{ insetInlineStart: x - RAIL / 2, width: RAIL, top: from, background: color, ...(to === undefined ? { bottom: 0 } : { height: to - from }) }}
    />
  )
}

function Node({ x, y = NODE_Y, kind }: { x: number; y?: number; kind: 'end' | 'change' | 'stop' }) {
  const size = { end: 20, change: 28, stop: 12 }[kind]
  return (
    <span
      aria-hidden
      className="absolute grid place-items-center rounded-full border-ink bg-surface"
      style={{ insetInlineStart: x - size / 2, top: y - size / 2, width: size, height: size, borderWidth: kind === 'stop' ? 2 : 3 }}
    >
      {kind === 'change' && <span className="size-3 rounded-full border-[3px] border-ink" />}
    </span>
  )
}

const Row = ({ children, rails }: { children: ReactNode; rails: ReactNode }) => (
  <div className="relative ps-[68px]">
    {rails}
    {children}
  </div>
)

function Ride({ leg, index }: { leg: RouteLeg; index: number }) {
  const { t } = useTranslation()
  const { name } = useFormat()
  const [open, setOpen] = useState(false)
  const id = useId()
  const between = leg.stops.slice(1, -1)
  const x = lane(index)
  return (
    <>
      <Row rails={<Rail x={x} color={leg.line.color} />}>
        <div className="pt-2 pb-5">
          <div className="flex items-start gap-2.5">
            <LineBadge line={leg.line} />
            <div className="min-w-0">
              <p className="font-medium">{t(index === 0 ? 'route.board' : 'route.changeTo', { line: name(leg.line) })}</p>
              <p className="text-[15px] text-muted">{t('route.towards', { name: name(leg.towards) })}</p>
            </div>
          </div>
          {between.length > 3 && (
            <button
              type="button"
              aria-expanded={open}
              aria-controls={id}
              onClick={() => setOpen(!open)}
              className="mt-1 -ms-1 inline-flex min-h-11 items-center gap-1 rounded-control px-1 font-medium text-action hover:underline"
            >
              {open ? t('route.hide') : t('route.show', { count: between.length })}
              <ChevronDown size={18} aria-hidden className={`transition-transform ${open ? 'rotate-180' : ''}`} />
            </button>
          )}
        </div>
      </Row>
      <ul id={id} hidden={between.length > 3 && !open}>
        {between.map((s) => (
          <li key={s.id}>
            <Row
              rails={
                <>
                  <Rail x={x} color={leg.line.color} />
                  <Node x={x} y={14} kind="stop" />
                </>
              }
            >
              <span className="block pb-3 text-[15px] leading-7">{name(s)}</span>
            </Row>
          </li>
        ))}
      </ul>
    </>
  )
}

export function RouteStrip({ legs }: { legs: RouteLeg[] }) {
  const { t } = useTranslation()
  const last = legs[legs.length - 1]
  return (
    <ol aria-label={t('route.steps')}>
      {legs.map((leg, i) => {
        const x = lane(i)
        const prev = legs[i - 1]
        return (
          <li key={i}>
            <Row
              rails={
                <>
                  {prev && <Rail x={lane(i - 1)} color={prev.line.color} to={NODE_Y} />}
                  {prev && (
                    <span
                      aria-hidden
                      className="absolute"
                      style={{ insetInlineStart: LANES[0] - RAIL / 2, width: LANES[1] - LANES[0] + RAIL, top: NODE_Y - RAIL / 2, height: RAIL, background: leg.line.color }}
                    />
                  )}
                  <Rail x={x} color={leg.line.color} from={NODE_Y} />
                  <Node x={prev ? lane(i - 1) : x} kind={prev ? 'change' : 'end'} />
                </>
              }
            >
              <StationSign station={leg.stops[0]} />
            </Row>
            <Ride leg={leg} index={i} />
          </li>
        )
      })}
      <li>
        <Row
          rails={
            <>
              <Rail x={lane(legs.length - 1)} color={last.line.color} to={NODE_Y} />
              <Node x={lane(legs.length - 1)} kind="end" />
            </>
          }
        >
          <StationSign station={last.stops[last.stops.length - 1]} />
          <p className="text-[15px] text-muted">{t('route.arrive')}</p>
        </Row>
      </li>
    </ol>
  )
}

/** One line drawn end to end, for line pages. Closed and planned stations break the rail. */
export function LineStrip({
  stations,
  color,
  renderName,
}: {
  stations: Station[]
  color: string
  renderName: (s: Station) => ReactNode
}) {
  return (
    <ol>
      {stations.map((s, i) => {
        const change = s.lines.length > 1
        const off = s.status !== 'OPEN'
        const isEnd = i === 0 || i === stations.length - 1
        return (
          <li key={s.id} className="relative flex min-h-12 items-start ps-12">
            <Fragment>
              {i > 0 && <Rail x={18} color={off ? 'var(--border-strong)' : color} to={NODE_Y} />}
              {i < stations.length - 1 && <Rail x={18} color={off ? 'var(--border-strong)' : color} from={NODE_Y} />}
              <Node x={18} kind={change ? 'change' : isEnd ? 'end' : 'stop'} />
            </Fragment>
            <div className="flex min-w-0 flex-wrap items-center gap-x-2.5 gap-y-1 pt-0.5 pb-3">
              {renderName(s)}
              {change && s.lines.filter((l) => l.color !== color).map((l) => <LineBadge key={l.id} line={l} size="sm" />)}
              {off && <StatusLabel status={s.status} />}
            </div>
          </li>
        )
      })}
    </ol>
  )
}
