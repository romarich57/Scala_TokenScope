import { useMutation, useQuery, useQueryClient, type QueryClient } from '@tanstack/react-query'
import { getCurrentUser, login, logout, register } from '../../data/auth'
import type { Credentials, User } from '../../data/types'

/** Cache key of the signed-in user: `null` means signed out, which shows the sign-in page. */
export const SESSION_KEY = ['auth', 'session'] as const

export function useSession() {
  return useQuery({ queryKey: SESSION_KEY, queryFn: getCurrentUser, staleTime: Infinity })
}

/**
 * Switches the interface to another account, or to the signed-out state. Every other cached query
 * is dropped, so no data of the previous user can be shown to the next one.
 */
export function switchAccount(client: QueryClient, user: User | null): void {
  client.setQueryData(SESSION_KEY, user)
  client.removeQueries({ predicate: (query) => query.queryKey[0] !== SESSION_KEY[0] })
}

/** Signs in, or creates the account first and then signs in. */
export function useSignIn() {
  const client = useQueryClient()
  return useMutation({
    mutationFn: async ({ credentials, createAccount }: { credentials: Credentials; createAccount: boolean }) => {
      if (createAccount) await register(credentials)
      return login(credentials)
    },
    onSuccess: (user) => switchAccount(client, user),
  })
}

export function useSignOut() {
  const client = useQueryClient()
  return useMutation({
    mutationFn: logout,
    // Even if the call fails (session already gone, backend restarted), the user asked to leave.
    onSettled: () => switchAccount(client, null),
  })
}
