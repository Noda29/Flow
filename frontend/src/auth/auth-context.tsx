import { useQueryClient } from '@tanstack/react-query'
import { useCallback, useMemo, useSyncExternalStore, type ReactNode } from 'react'
import { useMe } from '@/api/generated/users/users'
import { tokenStore } from './token-store'
import { toRole } from './roles'
import { AuthContext, type AuthState } from './use-auth'

export function AuthProvider({ children }: { children: ReactNode }) {
  const queryClient = useQueryClient()
  // Re-render whenever the token appears or disappears (login, logout, 401).
  const token = useSyncExternalStore(tokenStore.subscribe, tokenStore.get)

  // The token alone says nothing about the user: /api/users/me returns name and role.
  const me = useMe({ query: { enabled: token !== null, staleTime: 5 * 60_000, retry: false } })

  const signIn = useCallback((newToken: string, remember: boolean) => tokenStore.set(newToken, remember), [])

  const signOut = useCallback(() => {
    tokenStore.clear()
    queryClient.clear() // no cached data of the previous user stays in memory
  }, [queryClient])

  const value = useMemo<AuthState>(
    () => ({
      token,
      user: token ? me.data : undefined,
      role: token ? toRole(me.data?.role) : undefined,
      isLoading: token !== null && me.isPending,
      isError: token !== null && me.isError,
      retry: () => void me.refetch(),
      signIn,
      signOut,
    }),
    [token, me, signIn, signOut],
  )

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}
