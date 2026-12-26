import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Link, useNavigate } from 'react-router'
import { ApiError } from '../../shared/api/client'
import { useAuth } from '../../shared/auth/AuthContext'
import { Button, Notice, Page } from '../../shared/ui'

export default function RegisterPage() {
  const { t, i18n } = useTranslation()
  const { register, user } = useAuth()
  const navigate = useNavigate()
  const [name, setName] = useState('')
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [error, setError] = useState<string | null>(null)
  const [submitting, setSubmitting] = useState(false)

  if (user) {
    navigate('/me', { replace: true })
    return null
  }

  async function onSubmit(e: React.FormEvent) {
    e.preventDefault()
    setError(null)
    setSubmitting(true)
    try {
      await register({
        name: name.trim(),
        email: email.trim().toLowerCase(),
        password,
        language: i18n.language,
      })
      navigate('/me', { replace: true })
    } catch (err) {
      setError(err instanceof ApiError ? err.code : 'SERVER')
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <Page title={t('auth.registerTitle')}>
      <form onSubmit={onSubmit} className="grid max-w-md gap-4">
        {error && <Notice kind="danger">{t(`error.${error}`, t('error.SERVER'))}</Notice>}
        <label className="grid gap-1">
          <span className="font-medium">{t('auth.name')}</span>
          <input
            type="text"
            required
            maxLength={120}
            autoComplete="name"
            className="min-h-11 rounded-control border border-strong bg-surface px-3"
            value={name}
            onChange={(e) => setName(e.target.value)}
          />
        </label>
        <label className="grid gap-1">
          <span className="font-medium">{t('auth.email')}</span>
          <input
            type="email"
            required
            autoComplete="email"
            className="min-h-11 rounded-control border border-strong bg-surface px-3"
            value={email}
            onChange={(e) => setEmail(e.target.value)}
          />
        </label>
        <label className="grid gap-1">
          <span className="font-medium">{t('auth.password')}</span>
          <input
            type="password"
            required
            minLength={8}
            maxLength={100}
            autoComplete="new-password"
            className="min-h-11 rounded-control border border-strong bg-surface px-3"
            value={password}
            onChange={(e) => setPassword(e.target.value)}
          />
          <span className="text-sm text-muted">{t('auth.passwordHint')}</span>
        </label>
        <Button type="submit" disabled={submitting}>
          {submitting ? t('auth.signingUp') : t('auth.signUp')}
        </Button>
        <p className="text-muted">
          {t('auth.haveAccount')}{' '}
          <Link to="/login" className="font-medium text-action hover:underline">
            {t('auth.logIn')}
          </Link>
        </p>
      </form>
    </Page>
  )
}
