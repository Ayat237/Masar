import { useQueryClient } from '@tanstack/react-query'
import { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState, type ReactNode } from 'react'
import { ApiError, api, setTokenProvider, type LoginRequest, type RegisterRequest } from '../api/client'
import type { User } from '../api/schemas'

type AuthState = {
  user: User | null
  initializing: boolean
  login: (body: LoginRequest) => Promise<User>
  register: (body: RegisterRequest) => Promise<User>
  logout: () => Promise<void>
}

const AuthCtx = createContext<AuthState | null>(null)

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<User | null>(null)
  const [initializing, setInitializing] = useState(true)
  const tokenRef = useRef<string | null>(null)
  const qc = useQueryClient()

  useEffect(() => {
    setTokenProvider(() => tokenRef.current)
  }, [])

  const apply = useCallback((accessToken: string, nextUser: User) => {
    tokenRef.current = accessToken
    setUser(nextUser)
  }, [])

  const clear = useCallback(() => {
    tokenRef.current = null
    setUser(null)
    qc.removeQueries({ queryKey: ['me'] })
  }, [qc])

  useEffect(() => {
    let cancelled = false
    api.auth
      .refresh()
      .then((res) => {
        if (!cancelled) apply(res.accessToken, res.user)
      })
      .catch(() => {})
      .finally(() => {
        if (!cancelled) setInitializing(false)
      })
    return () => {
      cancelled = true
    }
  }, [apply])

  const value = useMemo<AuthState>(
    () => ({
      user,
      initializing,
      async login(body) {
        const res = await api.auth.login(body)
        apply(res.accessToken, res.user)
        qc.invalidateQueries({ queryKey: ['me'] })
        return res.user
      },
      async register(body) {
        const res = await api.auth.register(body)
        apply(res.accessToken, res.user)
        qc.invalidateQueries({ queryKey: ['me'] })
        return res.user
      },
      async logout() {
        try {
          await api.auth.logout()
        } catch (e) {
          if (!(e instanceof ApiError)) throw e
        }
        clear()
      },
    }),
    [user, initializing, apply, clear, qc],
  )

  return <AuthCtx.Provider value={value}>{children}</AuthCtx.Provider>
}

export function useAuth(): AuthState {
  const ctx = useContext(AuthCtx)
  if (!ctx) throw new Error('useAuth must be used inside <AuthProvider>')
  return ctx
}
