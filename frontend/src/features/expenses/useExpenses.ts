import { useInfiniteQuery, useMutation, useQueryClient } from '@tanstack/react-query'
import { activityKey } from '@/features/activity/useActivity'
import { groupKey } from '@/features/groups/useGroups'
import { api } from '@/lib/api/client'
import type { Complete } from '@/lib/api/complete'
import { expectOk, unwrap } from '@/lib/api/errors'
import type { components } from '@/lib/api/schema'

export type Expense = Complete<components['schemas']['ExpenseResponse']>
export type SplitType = Expense['splitType']
export type NewExpense = components['schemas']['CreateExpenseRequest']

const expensesKey = (groupId: number) => [...groupKey(groupId), 'expenses'] as const

/**
 * Money in a group moved, so its expenses, balances, payments and feed are all out of date.
 * They share the group's key prefix, which makes that one call.
 */
export function useRefreshGroup(groupId: number) {
  const queryClient = useQueryClient()
  return () => {
    void queryClient.invalidateQueries({ queryKey: groupKey(groupId) })
    void queryClient.invalidateQueries({ queryKey: activityKey })
  }
}

/** Newest first, a page at a time. */
export function useExpenses(groupId: number) {
  return useInfiniteQuery({
    queryKey: expensesKey(groupId),
    initialPageParam: undefined as string | undefined,
    queryFn: async ({ pageParam }) => {
      const page = unwrap(
        await api.GET('/api/groups/{groupId}/expenses', {
          params: { path: { groupId }, query: { after: pageParam } },
        }),
        'Could not load the expenses',
      )
      return { items: page.items as Expense[], nextCursor: page.nextCursor ?? undefined }
    },
    getNextPageParam: (page) => page.nextCursor,
  })
}

export function useAddExpense(groupId: number) {
  const refresh = useRefreshGroup(groupId)
  return useMutation({
    mutationFn: async (expense: NewExpense) => {
      unwrap(
        await api.POST('/api/groups/{groupId}/expenses', {
          params: { path: { groupId } },
          body: expense,
        }),
        'Could not add the expense',
      )
    },
    onSuccess: refresh,
  })
}

/** Sends the version that was read. A 409 means someone else changed the expense since. */
export function useReplaceExpense(groupId: number, expense: Pick<Expense, 'id' | 'version'>) {
  const refresh = useRefreshGroup(groupId)
  return useMutation({
    mutationFn: async (replacement: NewExpense) => {
      unwrap(
        await api.PUT('/api/groups/{groupId}/expenses/{expenseId}', {
          params: { path: { groupId, expenseId: expense.id } },
          body: { ...replacement, version: expense.version },
        }),
        'Could not save the expense',
      )
    },
    onSuccess: refresh,
  })
}

export function useDeleteExpense(groupId: number) {
  const refresh = useRefreshGroup(groupId)
  return useMutation({
    mutationFn: async (expenseId: number) => {
      expectOk(
        await api.DELETE('/api/groups/{groupId}/expenses/{expenseId}', {
          params: { path: { groupId, expenseId } },
        }),
        'Could not delete the expense',
      )
    },
    onSuccess: refresh,
  })
}
