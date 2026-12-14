import { Suspense, type ReactNode } from 'react'
import { createBrowserRouter } from 'react-router'
import { RequireAuth, RequireRole } from '@/auth/require-auth'
import { ACCESS } from '@/auth/roles'
import { AppLayout } from '@/components/layout/app-layout'
import { ComingSoonPage } from '@/pages/coming-soon-page'
import { ListSkeleton } from '@/components/states'
import { LoginPage } from '@/pages/login/login-page'
import { AdminPage, DashboardPage, LearningPage, ProgressPage } from './lazy-pages'

const page = (node: ReactNode) => <Suspense fallback={<ListSkeleton rows={4} />}>{node}</Suspense>

/**
 * Client routes. Spring Boot forwards every non-/api GET to index.html (SPA fallback),
 * so a refresh on /learning lands here and this router picks the screen.
 * Tasks, notes, community, feed and calendar belong to Аман's screens: placeholders until merged.
 */
export const router = createBrowserRouter([
  { path: '/login', element: <LoginPage /> },
  {
    element: <RequireAuth />,
    children: [
      {
        element: <AppLayout />,
        children: [
          { index: true, element: page(<DashboardPage />) },
          {
            path: 'learning/:tab?',
            element: (
              <RequireRole roles={ACCESS.learning}>
                {page(<LearningPage />)}
              </RequireRole>
            ),
          },
          {
            path: 'progress',
            element: (
              <RequireRole roles={ACCESS.progress}>
                {page(<ProgressPage />)}
              </RequireRole>
            ),
          },
          {
            path: 'admin/:tab?',
            element: <RequireRole roles={ACCESS.admin}>{page(<AdminPage />)}</RequireRole>,
          },
          { path: 'tasks', element: <ComingSoonPage title="Мои задачи" /> },
          { path: 'notes', element: <ComingSoonPage title="Идеи и заметки" /> },
          { path: 'community', element: <ComingSoonPage title="Сообщество" /> },
          { path: 'feed', element: <ComingSoonPage title="Лента" /> },
          { path: 'calendar', element: <ComingSoonPage title="Календарь" /> },
          { path: 'portfolio', element: <ComingSoonPage title="Портфолио" /> },
          { path: 'assistant', element: <ComingSoonPage title="Помощник Флоу" /> },
          { path: '*', element: <ComingSoonPage title="Страница не найдена" /> },
        ],
      },
    ],
  },
])
