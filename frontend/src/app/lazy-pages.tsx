import { lazy } from 'react'

// Screens with charts are loaded on demand: the login page doesn't download Recharts.
export const DashboardPage = lazy(() => import('@/pages/dashboard/dashboard-page').then((m) => ({ default: m.DashboardPage })))
export const LearningPage = lazy(() => import('@/pages/learning/learning-page').then((m) => ({ default: m.LearningPage })))
export const ProgressPage = lazy(() => import('@/pages/progress/progress-page').then((m) => ({ default: m.ProgressPage })))
export const AdminPage = lazy(() => import('@/pages/admin/admin-page').then((m) => ({ default: m.AdminPage })))
export const TasksPage = lazy(() => import('@/pages/tasks/tasks-page').then((m) => ({ default: m.TasksPage })))
export const NotesPage = lazy(() => import('@/pages/notes/notes-page').then((m) => ({ default: m.NotesPage })))
export const CommunityPage = lazy(() => import('@/pages/community/community-page').then((m) => ({ default: m.CommunityPage })))
export const FeedPage = lazy(() => import('@/pages/feed/feed-page').then((m) => ({ default: m.FeedPage })))
export const CalendarPage = lazy(() => import('@/pages/calendar/calendar-page').then((m) => ({ default: m.CalendarPage })))
export const AssistantPage = lazy(() => import('@/pages/assistant/assistant-page').then((m) => ({ default: m.AssistantPage })))
export const PortfolioPage = lazy(() => import('@/pages/portfolio/portfolio-page').then((m) => ({ default: m.PortfolioPage })))
