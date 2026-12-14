import type { ReactNode } from 'react'
import { Navigate, Outlet, useLocation } from 'react-router'
import { ErrorState, ListSkeleton } from '@/components/states'
import { useAuth } from './use-auth'
import { type Role } from './roles'

/** Route guard: no token → /login (remembering where the user wanted to go). */
export function RequireAuth() {
  const { token, isLoading, isError, retry, user } = useAuth()
  const location = useLocation()

  if (!token) return <Navigate to="/login" replace state={{ from: location.pathname }} />
  if (isError) return <ErrorState message="Сервер недоступен" onRetry={retry} className="py-24" />
  if (isLoading || !user)
    return (
      <div className="mx-auto max-w-md p-8">
        <ListSkeleton rows={4} />
      </div>
    )
  return <Outlet />
}

/** Renders children only for the listed roles, otherwise sends the user home. */
export function RequireRole({ roles, children }: { roles: readonly Role[]; children: ReactNode }) {
  const { role } = useAuth()
  if (!role || !roles.includes(role)) return <Navigate to="/" replace />
  return <>{children}</>
}
