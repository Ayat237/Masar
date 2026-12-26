import { Trash2 } from 'lucide-react'
import { Suspense } from 'react'
import { useTranslation } from 'react-i18next'
import { Link, Navigate } from 'react-router'
import {
  useMyFavorites,
  useMyRecentSearches,
  useMySavedRoutes,
  useRemoveFavorite,
  useRemoveSavedRoute,
} from '../../shared/api/me-queries'
import type { RecentSearch, SavedRoute, Station } from '../../shared/api/schemas'
import { useAuth } from '../../shared/auth/AuthContext'
import { Button, Failure, Loading, Notice, Page, StationSign } from '../../shared/ui'
import { useFormat } from '../../shared/lib/format'

export default function AccountPage() {
  const { t } = useTranslation()
  const { user, initializing, logout } = useAuth()

  if (initializing) return <Page title={t('me.title')}><Loading /></Page>
  if (!user) return <Navigate to="/login" replace />

  return (
    <Page title={t('me.title')} intro={t('me.loggedInAs', { name: user.name })}>
      <div className="flex justify-end">
        <Button kind="secondary" onClick={() => void logout()}>{t('auth.logOut')}</Button>
      </div>
      <Suspense fallback={<Loading />}>
        <Favorites />
        <Routes />
        <Recent />
      </Suspense>
    </Page>
  )
}

function Section({ title, children }: { title: string; children: React.ReactNode }) {
  return (
    <section className="mt-10">
      <h2 className="mb-3 text-xl font-bold">{title}</h2>
      {children}
    </section>
  )
}

function Favorites() {
  const { t } = useTranslation()
  const { data, isPending, error, refetch } = useMyFavorites()
  const remove = useRemoveFavorite()
  if (isPending) return <Section title={t('me.favorites')}><Loading /></Section>
  if (error) return <Section title={t('me.favorites')}><Failure error={error} retry={() => void refetch()} /></Section>
  if (!data?.length) return <Section title={t('me.favorites')}><Notice>{t('me.noFavorites')}</Notice></Section>
  return (
    <Section title={t('me.favorites')}>
      <ul className="grid gap-2">
        {data.map((s: Station) => (
          <li key={s.id} className="flex items-center gap-3 rounded-panel border border-soft bg-surface px-4 py-3">
            <Link to={`/stations/${s.id}`} className="min-w-0 grow hover:text-action">
              <StationSign station={s} />
            </Link>
            <button
              type="button"
              aria-label={t('me.remove')}
              className="rounded-control p-2 text-muted hover:text-danger"
              onClick={() => remove.mutate(s.id)}
              disabled={remove.isPending}
            >
              <Trash2 size={18} />
            </button>
          </li>
        ))}
      </ul>
    </Section>
  )
}

function Routes() {
  const { t } = useTranslation()
  const { data, isPending, error, refetch } = useMySavedRoutes()
  const remove = useRemoveSavedRoute()
  if (isPending) return <Section title={t('me.savedRoutes')}><Loading /></Section>
  if (error) return <Section title={t('me.savedRoutes')}><Failure error={error} retry={() => void refetch()} /></Section>
  if (!data?.length) return <Section title={t('me.savedRoutes')}><Notice>{t('me.noSaved')}</Notice></Section>
  return (
    <Section title={t('me.savedRoutes')}>
      <ul className="grid gap-2">
        {data.map((r: SavedRoute) => (
          <li key={r.routeId} className="flex items-center gap-3 rounded-panel border border-soft bg-surface px-4 py-3">
            <Link
              to={r.fromStationId && r.toStationId ? `/?from=${r.fromStationId}&to=${r.toStationId}&opt=FEWEST_STOPS&go=1` : '/'}
              className="min-w-0 grow"
            >
              <div className="font-medium">{r.name || `${r.fromStationId ?? '?'} → ${r.toStationId ?? '?'}`}</div>
              <div className="text-sm text-muted">
                {t('me.routeMeta', {
                  stops: r.stopCount ?? 0,
                  transfers: r.transferCount ?? 0,
                  fare: r.fareEgp == null ? t('fare.unavailable') : t('fare.egp', { value: r.fareEgp }),
                })}
              </div>
            </Link>
            <button
              type="button"
              aria-label={t('me.remove')}
              className="rounded-control p-2 text-muted hover:text-danger"
              onClick={() => remove.mutate(r.routeId)}
              disabled={remove.isPending}
            >
              <Trash2 size={18} />
            </button>
          </li>
        ))}
      </ul>
    </Section>
  )
}

function Recent() {
  const { t } = useTranslation()
  const { lang } = useFormat()
  const { data, isPending, error, refetch } = useMyRecentSearches()
  if (isPending) return <Section title={t('me.recentSearches')}><Loading /></Section>
  if (error) return <Section title={t('me.recentSearches')}><Failure error={error} retry={() => void refetch()} /></Section>
  if (!data?.length) return <Section title={t('me.recentSearches')}><Notice>{t('me.noSearches')}</Notice></Section>
  return (
    <Section title={t('me.recentSearches')}>
      <ul className="grid gap-2">
        {data.map((s: RecentSearch) => {
          const fromName = (lang === 'ar' ? s.fromNameAr : s.fromNameEn) ?? s.fromStationId ?? '?'
          const toName = (lang === 'ar' ? s.toNameAr : s.toNameEn) ?? s.toStationId ?? '?'
          return (
            <li key={s.searchId}>
              <Link
                to={s.fromStationId && s.toStationId ? `/?from=${s.fromStationId}&to=${s.toStationId}&opt=${s.optimization}&go=1` : '/'}
                className="flex items-center gap-3 rounded-panel border border-soft bg-surface px-4 py-3 hover:border-action"
              >
                <div className="min-w-0 grow">
                  <div className="font-medium">{t('planner.trip', { from: fromName, to: toName })}</div>
                  <div className="text-sm text-muted">{t(`pref.${s.optimization}`)} · {s.at ? new Date(s.at).toLocaleString() : ''}</div>
                </div>
              </Link>
            </li>
          )
        })}
      </ul>
    </Section>
  )
}
