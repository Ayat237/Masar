import { useQuery } from '@tanstack/react-query'
import { useTranslation } from 'react-i18next'
import { api } from '../../shared/api/client'
import { Failure, Loading } from '../../shared/ui'

export default function AdminUsers() {
  const { t } = useTranslation()
  const { data, isPending, error, refetch } = useQuery({
    queryKey: ['admin', 'users'],
    queryFn: () => api.admin.users(100),
    staleTime: 60_000,
  })

  return (
    <section className="mt-10">
      <h2 className="mb-3 text-xl font-bold">{t('admin.users')}</h2>
      {isPending && <Loading />}
      {error && <Failure error={error} retry={() => void refetch()} />}
      {data && (
        <div className="overflow-x-auto">
          <table className="w-full text-sm">
            <thead>
              <tr className="border-b border-soft text-muted">
                <th className="py-2 text-start font-medium">{t('admin.name')}</th>
                <th className="py-2 text-start font-medium">{t('admin.email')}</th>
                <th className="py-2 text-start font-medium">{t('admin.role')}</th>
                <th className="py-2 text-end font-medium">{t('admin.searches')}</th>
                <th className="py-2 text-end font-medium">{t('admin.favorites')}</th>
                <th className="py-2 text-end font-medium">{t('admin.savedRoutes')}</th>
                <th className="py-2 text-start font-medium">{t('admin.lastLogin')}</th>
              </tr>
            </thead>
            <tbody>
              {data.map((u) => (
                <tr key={u.userId} className="border-b border-soft">
                  <td className="py-2">{u.name}</td>
                  <td className="py-2 text-muted">{u.email}</td>
                  <td className="py-2">
                    <span className={`rounded-label px-2 py-0.5 text-xs font-medium ${u.role === 'ADMIN' ? 'bg-accent-bg text-accent' : 'bg-ground text-muted'}`}>
                      {u.role}
                    </span>
                  </td>
                  <td className="py-2 text-end tabular">{u.searchCount}</td>
                  <td className="py-2 text-end tabular">{u.favoriteCount}</td>
                  <td className="py-2 text-end tabular">{u.savedRouteCount}</td>
                  <td className="py-2 text-muted">
                    {u.lastLoginAt ? new Date(u.lastLoginAt).toLocaleString() : '—'}
                  </td>
                </tr>
              ))}
              {!data.length && (
                <tr><td colSpan={7} className="py-6 text-center text-muted">{t('admin.empty')}</td></tr>
              )}
            </tbody>
          </table>
        </div>
      )}
    </section>
  )
}
