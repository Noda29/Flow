import { lazy } from 'react'

// Screens with charts are loaded on demand: the login page doesn't download Recharts.
export const DashboardPage = lazy(() => import('@/pages/dashboard/dashboard-page').then((m) => ({ default: m.DashboardPage })))
export const LearningPage = lazy(() => import('@/pages/learning/learning-page').then((m) => ({ default: m.LearningPage })))
export const ProgressPage = lazy(() => import('@/pages/progress/progress-page').then((m) => ({ default: m.ProgressPage })))
export const AdminPage = lazy(() => import('@/pages/admin/admin-page').then((m) => ({ default: m.AdminPage })))
