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
    // Drop every cached answer: the next person to sign in must not see this one's data.
    onSuccess: () => queryClient.clear(),
  })
}

/** Hands the browser to Spring, which runs the Google flow and sets the session cookie. */
export function startGoogleSignIn() {
  window.location.assign('/oauth2/authorization/google')
}
