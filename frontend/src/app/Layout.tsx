import { Menu, Moon, ShieldCheck, Sparkles, Sun, User as UserIcon, X } from 'lucide-react'
import { Suspense, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Link, NavLink, Outlet } from 'react-router'
import { useAuth } from '../shared/auth/AuthContext'
import { buttonStyles, Loading } from '../shared/ui'
import { setTheme, useTheme } from './theme'

const links = [
  ['/', 'plan'],
  ['/lines', 'lines'],
  ['/stations', 'stations'],
  ['/fares', 'fares'],
] as const

function Logo() {
  return (
    <svg viewBox="0 0 32 32" className="size-8 shrink-0" aria-hidden>
      <path d="M0 16h32" stroke="var(--action)" strokeWidth="5" />
      <circle cx="16" cy="16" r="10" fill="var(--surface)" stroke="var(--ink)" strokeWidth="3" />
      <circle cx="16" cy="16" r="4.5" fill="var(--accent)" />
    </svg>
  )
}

export function Layout() {
  const { t, i18n } = useTranslation()
  const theme = useTheme()
  const { user } = useAuth()
  const [open, setOpen] = useState(false)
  const nav = (
    <ul className="grid gap-1 lg:flex">
      {links.map(([to, key]) => (
        <li key={to}>
          <NavLink
            to={to}
            end={to === '/'}
            onClick={() => setOpen(false)}
            className={({ isActive }) =>
              `flex min-h-11 items-center border-s-4 px-3 font-medium hover:text-action lg:h-16 lg:border-s-0 lg:border-b-4 lg:pt-1 ${
                isActive ? 'border-accent text-ink' : 'border-transparent text-muted'
              }`
            }
          >
            {t(`nav.${key}`)}
          </NavLink>
        </li>
      ))}
    </ul>
  )
  return (
    <div className="flex min-h-dvh flex-col">
      <a href="#main" className="sr-only focus:not-sr-only focus:absolute focus:z-50 focus:bg-surface focus:p-3">
        {t('skip')}
      </a>
      <header className="relative z-30 border-b border-soft bg-surface">
        <div className="flex h-16 items-center gap-2 px-4 md:px-6">
          <Link to="/" className="me-6 flex items-center gap-2.5 text-xl font-bold">
            <Logo /> {t('brand')}
          </Link>
          <nav className="hidden lg:block">{nav}</nav>
          <div className="ms-auto flex items-center">
            <button
              type="button"
              className={buttonStyles.quiet}
              aria-label={t('lang.label')}
              onClick={() => void i18n.changeLanguage(i18n.language === 'ar' ? 'en' : 'ar')}
            >
              <span lang={i18n.language === 'ar' ? 'en' : 'ar'}>{t('lang.switch')}</span>
            </button>
            <button
              type="button"
              className={buttonStyles.quiet}
              aria-label={t(theme === 'dark' ? 'theme.light' : 'theme.dark')}
              onClick={() => setTheme(theme === 'dark' ? 'light' : 'dark')}
            >
              {theme === 'dark' ? <Sun size={20} /> : <Moon size={20} />}
            </button>
            <NavLink
              to="/assistant"
              className={({ isActive }) =>
                `${buttonStyles.quiet} ${isActive ? 'text-action' : ''}`
              }
              aria-label={t('nav.assistant')}
              title={t('nav.assistant')}
            >
              <Sparkles size={20} aria-hidden />
            </NavLink>
            {user?.role === 'ADMIN' && (
              <NavLink
                to="/admin"
                className={({ isActive }) =>
                  `${buttonStyles.quiet} ${isActive ? 'text-action' : ''}`
                }
                aria-label={t('admin.title')}
                title={t('admin.title')}
              >
                <ShieldCheck size={20} aria-hidden />
              </NavLink>
            )}
            {user ? (
              <Link to="/me" className={buttonStyles.quiet} aria-label={t('me.title')}>
                <UserIcon size={20} aria-hidden />
                <span className="hidden sm:inline">{user.name}</span>
              </Link>
            ) : (
              <Link to="/login" className={buttonStyles.quiet}>{t('auth.logIn')}</Link>
            )}
            <button
              type="button"
              className={`${buttonStyles.quiet} lg:hidden`}
              aria-label={t('nav.menu')}
              aria-expanded={open}
              onClick={() => setOpen(!open)}
            >
              {open ? <X size={22} /> : <Menu size={22} />}
            </button>
          </div>
        </div>
        {open && <nav className="absolute inset-x-0 top-full border-b border-soft bg-surface p-3 shadow-lg lg:hidden">{nav}</nav>}
      </header>
      <main id="main" className="flex grow flex-col">
        <Suspense fallback={<div className="p-6"><Loading /></div>}>
          <Outlet />
        </Suspense>
      </main>
    </div>
  )
}
