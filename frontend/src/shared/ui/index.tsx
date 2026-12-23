import { AlertTriangle, Ban, CircleCheck, CircleDashed, CircleHelp, Construction, Info } from 'lucide-react'
import type { ButtonHTMLAttributes, ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import type { LineRef, Status } from '../api/schemas'
import { readableOn } from '../lib/color'
import { useFormat } from '../lib/format'

const base =
  'inline-flex items-center justify-center gap-2 rounded-control font-medium transition-colors disabled:opacity-60 disabled:cursor-not-allowed'
export const buttonStyles = {
  primary: `${base} min-h-[52px] px-5 bg-action text-on-action hover:bg-action-hover`,
  secondary: `${base} min-h-11 px-4 border border-strong bg-surface text-ink hover:border-action hover:text-action`,
  quiet: `${base} min-h-11 min-w-11 px-3 text-ink hover:bg-ground hover:text-action`,
}

export function Button({
  kind = 'primary',
  className = '',
  ...props
}: ButtonHTMLAttributes<HTMLButtonElement> & { kind?: keyof typeof buttonStyles }) {
  return <button type="button" className={`${buttonStyles[kind]} ${className}`} {...props} />
}

export function LineBadge({ line, size = 'md' }: { line: LineRef; size?: 'sm' | 'md' | 'lg' }) {
  const { name } = useFormat()
  const box = { sm: 'size-6 text-sm', md: 'size-7 text-base', lg: 'size-11 text-xl' }[size]
  return (
    <span
      role="img"
      aria-label={name(line)}
      title={name(line)}
      className={`inline-grid shrink-0 place-items-center rounded-label font-bold leading-none ${box}`}
      style={{ background: line.color, color: readableOn(line.color) }}
    >
      {line.badge}
    </span>
  )
}

/** Bilingual station name, set like the signs on the platform. */
export function StationSign({
  station,
  size = 'md',
}: {
  station: { nameEn: string; nameAr: string }
  size?: 'md' | 'lg'
}) {
  const { lang } = useFormat()
  const [main, other, otherLang] =
    lang === 'ar' ? [station.nameAr, station.nameEn, 'en'] : [station.nameEn, station.nameAr, 'ar']
  return (
    <span className="block">
      <span className={`block font-bold ${size === 'lg' ? 'text-[26px] leading-9' : 'text-xl leading-7'}`}>{main}</span>
      <span lang={otherLang} dir={otherLang === 'ar' ? 'rtl' : 'ltr'} className="block w-fit text-[15px] leading-6 text-muted">
        {other}
      </span>
    </span>
  )
}

const statusLook: Record<Status, [typeof Ban, string]> = {
  OPEN: [CircleCheck, 'text-accent bg-accent-bg'],
  CLOSED: [Ban, 'text-danger bg-danger-bg'],
  PLANNED: [CircleDashed, 'text-warning bg-warning-bg'],
  UNDER_CONSTRUCTION: [Construction, 'text-warning bg-warning-bg'],
  UNKNOWN: [CircleHelp, 'text-muted bg-ground'],
}
export function StatusLabel({ status }: { status: Status }) {
  const { t } = useTranslation()
  const [Icon, look] = statusLook[status]
  return (
    <span className={`inline-flex items-center gap-1.5 rounded-label px-2 py-0.5 text-sm font-medium ${look}`}>
      <Icon size={15} aria-hidden /> {t(`status.${status}`)}
    </span>
  )
}

export function Notice({ kind = 'info', children }: { kind?: 'info' | 'warning' | 'danger'; children: ReactNode }) {
  const look = {
    info: 'bg-accent-bg text-ink',
    warning: 'bg-warning-bg text-warning',
    danger: 'bg-danger-bg text-danger',
  }[kind]
  const Icon = kind === 'info' ? Info : AlertTriangle
  return (
    <div role={kind === 'danger' ? 'alert' : undefined} className={`flex gap-2.5 rounded-control px-3.5 py-3 text-[15px] leading-6 ${look}`}>
      <Icon size={19} className="mt-0.5 shrink-0" aria-hidden />
      <div className="min-w-0">{children}</div>
    </div>
  )
}

export function Page({ title, intro, children }: { title: string; intro?: string; children: ReactNode }) {
  return (
    <div className="mx-auto w-full max-w-4xl px-4 py-8 md:px-6 lg:py-10">
      <h1>{title}</h1>
      {intro && <p className="mt-1 max-w-prose text-muted">{intro}</p>}
      <div className="mt-6">{children}</div>
    </div>
  )
}

export function Loading({ label }: { label?: string }) {
  return (
    <div role="status" className="grid gap-3 py-2">
      <span className={label ? 'text-muted' : 'sr-only'}>{label ?? '…'}</span>
      {[70, 90, 55].map((w) => (
        <span key={w} className="h-5 animate-pulse rounded-label bg-soft" style={{ width: `${w}%` }} />
      ))}
    </div>
  )
}

export function Failure({ error, retry }: { error: unknown; retry?: () => void }) {
  const { t, i18n } = useTranslation()
  const code = error instanceof Error && 'code' in error ? String(error.code) : 'SERVER'
  return (
    <Notice kind="danger">
      <p>{i18n.exists(`error.${code}`) ? t(`error.${code}`) : t('error.SERVER')}</p>
      {retry && (
        <button type="button" onClick={retry} className="mt-1 min-h-11 font-bold underline underline-offset-4">
          {t('retry')}
        </button>
      )}
    </Notice>
  )
}
