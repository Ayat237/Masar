import { useSyncExternalStore } from 'react'

const listeners = new Set<() => void>()
const read = () => (document.documentElement.dataset.theme === 'dark' ? 'dark' : 'light')

export function setTheme(theme: 'light' | 'dark') {
  document.documentElement.dataset.theme = theme
  localStorage.setItem('masar.theme', theme)
  listeners.forEach((f) => f())
}

export const useTheme = () =>
  useSyncExternalStore((f) => {
    listeners.add(f)
    return () => listeners.delete(f)
  }, read)
