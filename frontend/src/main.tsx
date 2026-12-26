import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { lazy, StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { createBrowserRouter } from 'react-router'
import { RouterProvider } from 'react-router/dom'
import { Layout } from './app/Layout'
import { NotFound } from './app/NotFound'
import { PlannerPage } from './features/planner/PlannerPage'
import { AuthProvider } from './shared/auth/AuthContext'
import './index.css'
import './shared/i18n'

const LinesPage = lazy(() => import('./features/lines/LinesPage'))
const LinePage = lazy(() => import('./features/lines/LinePage'))
const StationsPage = lazy(() => import('./features/stations/StationsPage'))
const StationPage = lazy(() => import('./features/stations/StationPage'))
const FaresPage = lazy(() => import('./features/fares/FaresPage'))
const AssistantPage = lazy(() => import('./features/assistant/AssistantPage'))
const DesignPage = lazy(() => import('./features/design/DesignPage'))
const LoginPage = lazy(() => import('./features/auth/LoginPage'))
const RegisterPage = lazy(() => import('./features/auth/RegisterPage'))
const AccountPage = lazy(() => import('./features/account/AccountPage'))

const router = createBrowserRouter([
  {
    element: <Layout />,
    errorElement: <NotFound />,
    children: [
      { path: '/', element: <PlannerPage /> },
      { path: '/lines', element: <LinesPage /> },
      { path: '/lines/:lineId', element: <LinePage /> },
      { path: '/stations', element: <StationsPage /> },
      { path: '/stations/:stationId', element: <StationPage /> },
      { path: '/fares', element: <FaresPage /> },
      { path: '/assistant', element: <AssistantPage /> },
      { path: '/design', element: <DesignPage /> },
      { path: '/login', element: <LoginPage /> },
      { path: '/register', element: <RegisterPage /> },
      { path: '/me', element: <AccountPage /> },
      { path: '*', element: <NotFound /> },
    ],
  },
])
const queryClient = new QueryClient({ defaultOptions: { queries: { retry: 1 } } })

async function start() {
  if (import.meta.env.VITE_USE_MOCKS === 'true') {
    const { worker } = await import('./mocks/browser')
    await worker.start({ quiet: true, onUnhandledFrame: 'bypass' })
  }
  createRoot(document.getElementById('root')!).render(
    <StrictMode>
      <QueryClientProvider client={queryClient}>
        <AuthProvider>
          <RouterProvider router={router} />
        </AuthProvider>
      </QueryClientProvider>
    </StrictMode>,
  )
}
void start()
