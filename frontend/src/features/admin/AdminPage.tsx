import { useQuery } from '@tanstack/react-query'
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

  const stats = [
    { label: t('admin.stats.users'), value: data.users },
    { label: t('admin.stats.admins'), value: data.admins },
    { label: t('admin.stats.stations'), value: data.stations },
    { label: t('admin.stats.lines'), value: data.lines },
    { label: t('admin.stats.searches'), value: data.searches },
    { label: t('admin.stats.routes'), value: data.routes },
    { label: t('admin.stats.anonymous'), value: data.anonymousSessions },
  ]
  return (
    <section className="grid grid-cols-2 gap-3 sm:grid-cols-4">
      {stats.map((s) => (
        <div key={s.label} className="rounded-panel border border-soft bg-surface p-4">
          <div className="text-sm text-muted">{s.label}</div>
          <div className="text-2xl font-bold tabular">{s.value.toLocaleString()}</div>
        </div>
      ))}
    </section>
  )
}
