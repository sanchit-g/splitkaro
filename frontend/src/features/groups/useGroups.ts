import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { api } from '@/lib/api/client'
import { expectOk, unwrap } from '@/lib/api/errors'
import type { components } from '@/lib/api/schema'

export type GroupSummary = components['schemas']['GroupSummaryResponse']
export type Group = components['schemas']['GroupResponse']
export type Member = components['schemas']['MemberResponse']

export const groupsKey = ['groups'] as const
export const groupKey = (id: number) => ['groups', id] as const

/** Every group the signed-in user is in. */
export function useGroups() {
  return useQuery({
    queryKey: groupsKey,
    queryFn: async (): Promise<GroupSummary[]> =>
      unwrap(await api.GET('/api/groups'), 'Could not load your groups'),
  })
}

/** One group with its members. A 404 here means "not yours", which is all the caller needs. */
export function useGroup(id: number) {
  return useQuery({
    queryKey: groupKey(id),
    retry: false,
    queryFn: async (): Promise<Group> =>
      unwrap(
        await api.GET('/api/groups/{id}', { params: { path: { id } } }),
        'Could not load that group',
      ),
  })
}

export function useCreateGroup() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: async (name: string): Promise<Group> =>
      unwrap(
        await api.POST('/api/groups', { body: { name } }),
        'Could not create the group',
      ),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: groupsKey }),
  })
}

export function useRenameGroup(id: number) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: async (name: string): Promise<Group> =>
      unwrap(
        await api.PATCH('/api/groups/{id}', { params: { path: { id } }, body: { name } }),
        'Could not rename the group',
      ),
    onSuccess: (group) => {
      queryClient.setQueryData(groupKey(id), group)
      void queryClient.invalidateQueries({ queryKey: groupsKey })
    },
  })
}

/** The caller takes themselves out of the group. */
export function useLeaveGroup(id: number) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: async (): Promise<void> => {
      expectOk(
        await api.DELETE('/api/groups/{id}/members/me', { params: { path: { id } } }),
        'Could not leave the group',
      )
    },
    onSuccess: () => {
      queryClient.removeQueries({ queryKey: groupKey(id) })
      void queryClient.invalidateQueries({ queryKey: groupsKey })
    },
  })
}

/** The creator takes somebody else out. */
export function useRemoveMember(id: number) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: async (userId: number): Promise<void> => {
      expectOk(
        await api.DELETE('/api/groups/{id}/members/{userId}', {
          params: { path: { id, userId } },
        }),
        'Could not remove that member',
      )
    },
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: groupKey(id) })
      void queryClient.invalidateQueries({ queryKey: groupsKey })
    },
  })
}
