import { Suspense, type ReactNode } from 'react'
import { createBrowserRouter } from 'react-router'
import { RequireAuth, RequireRole } from '@/auth/require-auth'
import { ACCESS } from '@/auth/roles'
import { AppLayout } from '@/components/layout/app-layout'
import { ComingSoonPage } from '@/pages/coming-soon-page'
import { ListSkeleton } from '@/components/states'
import { LoginPage } from '@/pages/login/login-page'
import { NotFoundPage } from '@/pages/not-found-page'
import {
  AdminPage,
  AssistantPage,
  CalendarPage,
  CommunityPage,
  DashboardPage,
  FeedPage,
  LearningPage,
  NotesPage,
  ProgressPage,
  TasksPage,
} from './lazy-pages'

const page = (node: ReactNode) => <Suspense fallback={<ListSkeleton rows={4} />}>{node}</Suspense>

/**
 * Client routes. Spring Boot forwards every non-/api GET to index.html (SPA fallback),
 * so a refresh on /learning lands here and this router picks the screen.
 * Only /portfolio (Stretch) is still a «Скоро» placeholder.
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
          { path: 'tasks', element: page(<TasksPage />) },
          { path: 'notes', element: page(<NotesPage />) },
          { path: 'community', element: page(<CommunityPage />) },
          { path: 'feed', element: page(<FeedPage />) },
          { path: 'calendar', element: page(<CalendarPage />) },
          { path: 'portfolio', element: <ComingSoonPage titleKey="soon.portfolio" /> },
          {
            path: 'assistant',
            element: (
              <RequireRole roles={[...ACCESS.assistant, ...ACCESS.riskRadar]}>
                {page(<AssistantPage />)}
              </RequireRole>
            ),
          },
          { path: '*', element: <NotFoundPage /> },
        ],
      },
    ],
  },
])
