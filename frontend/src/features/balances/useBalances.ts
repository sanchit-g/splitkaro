import { useInfiniteQuery, useMutation, useQuery } from '@tanstack/react-query'
import { useRefreshGroup } from '@/features/expenses/useExpenses'
import { groupKey } from '@/features/groups/useGroups'
import { api } from '@/lib/api/client'
import type { Complete } from '@/lib/api/complete'
import { expectOk, unwrap } from '@/lib/api/errors'
import type { components } from '@/lib/api/schema'

export type GroupBalances = Complete<components['schemas']['GroupBalancesResponse']>
export type Payment = GroupBalances['payments'][number]
export type Settlement = Complete<components['schemas']['SettlementResponse']>

/** Balances and suggested payments come from one read, so they always agree with each other. */
export function useBalances(groupId: number) {
  return useQuery({
    queryKey: [...groupKey(groupId), 'balances'],
    queryFn: async () =>
      unwrap(
        await api.GET('/api/groups/{groupId}/balances', { params: { path: { groupId } } }),
        'Could not load the balances',
      ) as GroupBalances,
  })
}

export function useSettlements(groupId: number) {
  return useInfiniteQuery({
    queryKey: [...groupKey(groupId), 'settlements'],
    initialPageParam: undefined as string | undefined,
    queryFn: async ({ pageParam }) => {
      const page = unwrap(
        await api.GET('/api/groups/{groupId}/settlements', {
          params: { path: { groupId }, query: { after: pageParam } },
        }),
        'Could not load the payments',
      )
      return { items: page.items as Settlement[], nextCursor: page.nextCursor ?? undefined }
    },
    getNextPageParam: (page) => page.nextCursor,
  })
}

/** Records that money changed hands outside the app. It does not move any. */
export function useRecordPayment(groupId: number) {
  const refresh = useRefreshGroup(groupId)
  return useMutation({
    mutationFn: async (payment: Payment) => {
      unwrap(
        await api.POST('/api/groups/{groupId}/settlements', {
          params: { path: { groupId } },
          body: payment,
        }),
        'Could not record the payment',
      )
    },
    onSuccess: refresh,
  })
}

export function useDeletePayment(groupId: number) {
  const refresh = useRefreshGroup(groupId)
  return useMutation({
    mutationFn: async (settlementId: number) => {
      expectOk(
        await api.DELETE('/api/groups/{groupId}/settlements/{settlementId}', {
          params: { path: { groupId, settlementId } },
        }),
        'Could not delete the payment',
      )
    },
    onSuccess: refresh,
  })
}
