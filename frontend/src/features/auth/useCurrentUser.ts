import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { api } from '@/lib/api/client'
import type { components } from '@/lib/api/schema'

export type CurrentUser = components['schemas']['CurrentUserResponse']

export const currentUserKey = ['current-user'] as const

/**
 * The signed-in user, or `null` when nobody is. A 401 is the normal answer for a signed-out
 * visitor rather than a failure, so it resolves instead of throwing.
 */
export function useCurrentUser() {
  return useQuery({
    queryKey: currentUserKey,
    retry: false,
    staleTime: 5 * 60 * 1000,
    queryFn: async (): Promise<CurrentUser | null> => {
      const { data, response } = await api.GET('/api/me')
      if (response.status === 401) return null
      if (!data) throw new Error(`Could not load the signed-in user (${response.status})`)
      return data
    },
  })
}

export function useSignOut() {
  const queryClient = useQueryClient()

  return useMutation({
    mutationFn: async () => {
      const { response } = await api.POST('/api/logout')
      if (!response.ok) throw new Error(`Sign out failed (${response.status})`)
    },
    onSuccess: () => {
      // Say outright that nobody is signed in, which the mounted /api/me observer picks up
      // and acts on. Note the order: queryClient.clear() would drop that observer's query
      // from the cache and leave it holding its last result, so the app would sit there
      // still looking signed in.
      queryClient.setQueryData(currentUserKey, null)
      // Then drop everyone else's cached data so the next person to sign in cannot see it.
      queryClient.removeQueries({
        predicate: (query) => query.queryKey[0] !== currentUserKey[0],
      })
    },
  })
}

/** Hands the browser to Spring, which runs the Google flow and sets the session cookie. */
export function startGoogleSignIn() {
  window.location.assign('/oauth2/authorization/google')
}
