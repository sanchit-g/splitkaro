import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { api } from '@/lib/api/client'
import { expectOk, unwrap } from '@/lib/api/errors'
import type { components } from '@/lib/api/schema'
import { groupKey, groupsKey, type Group } from './useGroups'

export type InvitePreview = components['schemas']['InvitePreviewResponse']

export const invitePreviewKey = (token: string) => ['invite-preview', token] as const

/** Builds the link a person is actually sent. The backend returns only the token. */
export function inviteUrl(token: string): string {
  return `${window.location.origin}/join/${token}`
}

/**
 * Issues a link for a group.
 *
 * There is no query for "the current link": only the token's hash is stored, so an existing
 * link cannot be read back. Asking is always asking for a new one, and the previous link
 * stops working — which is why this is a mutation and why the UI says so.
 */
export function useIssueInviteLink(groupId: number) {
  return useMutation({
    mutationFn: async (): Promise<string> => {
      const link = unwrap(
        await api.POST('/api/groups/{id}/invite', { params: { path: { id: groupId } } }),
        'Could not create an invite link',
      )
      return link.token ?? ''
    },
  })
}

export function useRevokeInvite(groupId: number) {
  return useMutation({
    mutationFn: async (): Promise<void> => {
      expectOk(
        await api.DELETE('/api/groups/{id}/invite', { params: { path: { id: groupId } } }),
        'Could not retire the invite link',
      )
    },
  })
}

/** What a link leads to. Open to anyone holding it, so this works before signing in. */
export function useInvitePreview(token: string) {
  return useQuery({
    queryKey: invitePreviewKey(token),
    retry: false,
    queryFn: async (): Promise<InvitePreview> =>
      unwrap(
        await api.GET('/api/public/invites/{token}', { params: { path: { token } } }),
        'That invite link is not valid',
      ),
  })
}

export function useAcceptInvite() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: async (token: string): Promise<Group> =>
      unwrap(
        await api.POST('/api/invites/{token}/accept', { params: { path: { token } } }),
        'Could not join that group',
      ),
    onSuccess: (group) => {
      if (group.id !== undefined) queryClient.setQueryData(groupKey(group.id), group)
      void queryClient.invalidateQueries({ queryKey: groupsKey })
    },
  })
}
