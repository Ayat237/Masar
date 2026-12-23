import { useQuery, keepPreviousData } from '@tanstack/react-query'
import { X } from 'lucide-react'
import { useEffect, useId, useRef, useState, type KeyboardEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { api } from '../../shared/api/client'
import type { Station } from '../../shared/api/schemas'
import { useFormat } from '../../shared/lib/format'
import { LineBadge, StatusLabel } from '../../shared/ui'

type Props = { label: string; value: Station | null; onChange: (s: Station | null) => void; error?: string }

export function StationCombobox({ label, value, onChange, error }: Props) {
  const { t } = useTranslation()
  const { lang, name } = useFormat()
  const id = useId()
  const input = useRef<HTMLInputElement>(null)
  const [text, setText] = useState<string | null>(null) // null: not being edited
  const [q, setQ] = useState('')
  const [open, setOpen] = useState(false)
  const [active, setActive] = useState(-1)

  useEffect(() => {
    const timer = setTimeout(() => setQ(text ?? ''), 150)
    return () => clearTimeout(timer)
  }, [text])

  const { data = [], isFetching } = useQuery({
    queryKey: ['stations', 'search', q],
    queryFn: ({ signal }) => api.stations(q, signal),
    enabled: open,
    staleTime: 3_600_000,
    placeholderData: keepPreviousData,
  })
  const options = data.slice(0, 8)
  const pending = isFetching || (text ?? '') !== q

  const choose = (s: Station) => {
    if (s.status !== 'OPEN') return
    onChange(s)
    setText(null)
    setOpen(false)
    setActive(-1)
  }
  const onKeyDown = (e: KeyboardEvent) => {
    if (e.key === 'ArrowDown' || e.key === 'ArrowUp') {
      e.preventDefault()
      if (!open) return setOpen(true)
      const step = e.key === 'ArrowDown' ? 1 : -1
      if (options.length) setActive((a) => (a < 0 && step < 0 ? options.length - 1 : (a + step + options.length) % options.length))
    } else if (e.key === 'Enter' && open && options.length && !pending && (active >= 0 || text)) {
      e.preventDefault()
      choose(options[Math.max(active, 0)])
    } else if (e.key === 'Escape') {
      setOpen(false)
      setText(null)
    }
  }
  return (
    <div className="relative min-w-0 grow">
      <label htmlFor={id} className="block text-sm font-medium text-muted">
        {label}
      </label>
      <div className="flex items-center">
        <input
          ref={input}
          id={id}
          role="combobox"
          aria-expanded={open}
          aria-controls={`${id}-list`}
          aria-autocomplete="list"
          aria-activedescendant={open && active >= 0 && options[active] ? `${id}-${active}` : undefined}
          aria-invalid={!!error}
          aria-describedby={error ? `${id}-error` : undefined}
          autoComplete="off"
          placeholder={t('planner.placeholder')}
          value={text ?? (value ? name(value) : '')}
          onChange={(e) => {
            setText(e.target.value)
            setOpen(true)
            setActive(-1)
            if (value) onChange(null)
          }}
          onClick={() => setOpen(true)}
          onBlur={() => {
            setOpen(false)
            setActive(-1)
          }}
          onKeyDown={onKeyDown}
          className="h-9 w-full min-w-0 bg-transparent text-lg font-bold outline-none placeholder:font-normal placeholder:text-muted"
        />
        {(value || text) && (
          <button
            type="button"
            aria-label={`${t('planner.clear')}: ${label}`}
            onClick={() => {
              onChange(null)
              setText('')
              input.current?.focus()
            }}
            className="-my-2 grid size-11 shrink-0 place-items-center text-muted hover:text-ink"
          >
            <X size={18} />
          </button>
        )}
      </div>
      {error && (
        <p id={`${id}-error`} className="text-sm font-medium text-danger">
          {error}
        </p>
      )}
      <ul
        id={`${id}-list`}
        role="listbox"
        aria-label={label}
        hidden={!open || options.length === 0}
        className="absolute inset-x-0 top-full z-20 mt-2 max-h-80 overflow-auto rounded-control border border-strong bg-surface py-1 shadow-xl"
      >
        {options.map((s, i) => (
          <li
            key={s.id}
            id={`${id}-${i}`}
            role="option"
            aria-selected={i === active}
            aria-disabled={s.status !== 'OPEN'}
            onMouseDown={(e) => {
              e.preventDefault()
              choose(s)
            }}
            onMouseMove={() => setActive(i)}
            className={`flex cursor-pointer items-center gap-3 border-s-4 px-3 py-2 ${i === active ? 'border-accent bg-accent-bg' : 'border-transparent'}`}
          >
            <span className="min-w-0 grow">
              <span className="block font-medium">{name(s)}</span>
              <span lang={lang === 'ar' ? 'en' : 'ar'} className="block text-sm text-muted">
                {lang === 'ar' ? s.nameEn : s.nameAr}
              </span>
            </span>
            {s.status !== 'OPEN' && <StatusLabel status={s.status} />}
            <span className="flex gap-1">{s.lines.map((l) => <LineBadge key={l.id} line={l} size="sm" />)}</span>
          </li>
        ))}
      </ul>
      {open && text && !pending && options.length === 0 && (
        <p role="status" className="absolute inset-x-0 top-full z-20 mt-2 rounded-control border border-strong bg-surface p-3 shadow-xl">
          {t('planner.noMatch', { q: text })}
        </p>
      )}
    </div>
  )
}
