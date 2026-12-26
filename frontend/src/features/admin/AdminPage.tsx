import { useQuery } from '@tanstack/react-query'
import { Ghost, MapPin, Route as RouteIcon, Search, Shield, Train, Users } from 'lucide-react'
import { Suspense, lazy } from 'react'
import { useTranslation } from 'react-i18next'
import { Navigate } from 'react-router'
import { api } from '../../shared/api/client'
import { useAuth } from '../../shared/auth/AuthContext'
import { Failure, Loading, Page } from '../../shared/ui'

const AdminUsers = lazy(() => import('./AdminUsers'))
const AdminAnalytics = lazy(() => import('./AdminAnalytics'))

export default function AdminPage() {
  const { t } = useTranslation()
  const { user, initializing } = useAuth()

  if (initializing) return <Page title={t('admin.title')}><Loading /></Page>
  if (!user) return <Navigate to="/login" replace />
  if (user.role !== 'ADMIN') {
    return (
      <Page title={t('admin.title')}>
        <p className="text-danger">{t('admin.notAdmin')}</p>
      </Page>
    )
  }

  return (
    <Page title={t('admin.title')} intro={t('admin.intro')}>
      <Overview />
      <Suspense fallback={<Loading />}>
        <AdminAnalytics />
        <AdminUsers />
      </Suspense>
    </Page>
  )
}

function Overview() {
  const { t } = useTranslation()
  const { data, isPending, error, refetch } = useQuery({
    queryKey: ['admin', 'overview'],
    queryFn: api.admin.overview,
    staleTime: 60_000,
  })

  if (isPending) return <Loading />
  if (error) return <Failure error={error} retry={() => void refetch()} />

  const cards: { label: string; value: number; Icon: typeof Users; tint: string }[] = [
    { label: t('admin.stats.users'), value: data.users, Icon: Users, tint: 'text-action bg-action/10' },
    { label: t('admin.stats.admins'), value: data.admins, Icon: Shield, tint: 'text-accent bg-accent/10' },
    { label: t('admin.stats.stations'), value: data.stations, Icon: MapPin, tint: 'text-action bg-action/10' },
    { label: t('admin.stats.lines'), value: data.lines, Icon: Train, tint: 'text-accent bg-accent/10' },
    { label: t('admin.stats.searches'), value: data.searches, Icon: Search, tint: 'text-action bg-action/10' },
    { label: t('admin.stats.routes'), value: data.routes, Icon: RouteIcon, tint: 'text-accent bg-accent/10' },
    { label: t('admin.stats.anonymous'), value: data.anonymousSessions, Icon: Ghost, tint: 'text-muted bg-ground' },
  ]
  return (
    <section className="grid grid-cols-2 gap-3 sm:grid-cols-3 lg:grid-cols-4">
      {cards.map(({ label, value, Icon, tint }) => (
        <div key={label} className="flex items-center gap-3 rounded-panel border border-soft bg-surface p-4">
          <span className={`inline-grid size-11 place-items-center rounded-full ${tint}`}>
            <Icon size={20} aria-hidden />
          </span>
          <div className="min-w-0">
            <div className="truncate text-sm text-muted">{label}</div>
            <div className="text-2xl font-bold tabular">{value.toLocaleString()}</div>
          </div>
        </div>
      ))}
    </section>
  )
}
