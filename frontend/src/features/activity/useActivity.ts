import { useInfiniteQuery } from '@tanstack/react-query'
import { api } from '@/lib/api/client'
import { unwrap } from '@/lib/api/errors'
import type { Entry } from './sentences'

export const activityKey = ['activity'] as const

/** One group's history, or with no group, everything across the reader's groups. */
export function useActivity(groupId?: number) {
  return useInfiniteQuery({
    queryKey: [...activityKey, groupId ?? 'all'],
    // The feed is where people look for what others did, so it is never shown from memory alone.
    staleTime: 0,
    initialPageParam: undefined as string | undefined,
    queryFn: async ({ pageParam }) => {
      const query = { after: pageParam }
      const result =
        groupId === undefined
          ? await api.GET('/api/activity', { params: { query } })
          : await api.GET('/api/groups/{groupId}/activity', { params: { path: { groupId }, query } })
      const page = unwrap(result, 'Could not load the activity')
      return { items: page.items as Entry[], nextCursor: page.nextCursor ?? undefined }
    },
    getNextPageParam: (page) => page.nextCursor,
  })
}
