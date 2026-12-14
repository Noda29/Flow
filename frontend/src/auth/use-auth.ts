import { createContext, useContext } from 'react'
import type { UserResponse } from '@/api/generated/model'
import type { Role } from './roles'

export type AuthState = {
  token: string | null
  user: UserResponse | undefined
  role: Role | undefined
  /** True while the profile of a stored token is being loaded. */
  isLoading: boolean
  /** Profile request failed for a reason other than 401 (e.g. backend is down). */
  isError: boolean
  retry: () => void
  signIn: (token: string, remember: boolean) => void
  signOut: () => void
}

export const AuthContext = createContext<AuthState | null>(null)

export function useAuth(): AuthState {
  const ctx = useContext(AuthContext)
  if (!ctx) throw new Error('useAuth must be used inside <AuthProvider>')
  return ctx
}
