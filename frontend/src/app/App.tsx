import { MutationCache, QueryCache, QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { createBrowserRouter, RouterProvider } from 'react-router'
import { ApiError } from '../data/apiError'
import { AuthGate } from '../features/auth/AuthGate'
import { switchAccount } from '../features/auth/useSession'
import { DashboardPage } from '../features/dashboard/DashboardPage'
import { ProjectsPage } from '../features/projects/ProjectsPage'
import { RequestsPage } from '../features/requests/RequestsPage'
import { SettingsPage } from '../features/settings/SettingsPage'
import { Layout } from './Layout'
import { NotFoundPage } from './NotFoundPage'

/** A 401 on any call means the session has ended (logout elsewhere, backend restart): sign out. */
function signOutOnUnauthorized(error: Error): void {
  if (error instanceof ApiError && error.isUnauthorized) switchAccount(queryClient, null)
}

const queryClient = new QueryClient({
  queryCache: new QueryCache({ onError: signOutOnUnauthorized }),
  mutationCache: new MutationCache({ onError: signOutOnUnauthorized }),
  defaultOptions: {
    queries: {
      // A rejected request (4xx) will fail again; only an unreachable backend is worth one retry.
      retry: (failureCount, error) => failureCount < 1 && error instanceof ApiError && error.isUnavailable,
      refetchOnWindowFocus: false,
    },
  },
})

const router = createBrowserRouter([
  {
    element: (
      <AuthGate>
        <Layout />
      </AuthGate>
    ),
    children: [
      { index: true, element: <DashboardPage /> },
      { path: 'requests', element: <RequestsPage /> },
      { path: 'projects', element: <ProjectsPage /> },
      { path: 'settings', element: <SettingsPage /> },
      { path: '*', element: <NotFoundPage /> },
    ],
  },
])

export function App() {
  return (
    <QueryClientProvider client={queryClient}>
      <RouterProvider router={router} />
    </QueryClientProvider>
  )
}
