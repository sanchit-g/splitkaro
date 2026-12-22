import { useState } from 'react'
import type { People } from '@/features/groups/people'
import { ApiError } from '@/lib/api/errors'
import { onDay } from '@/lib/dates'
import { rupees } from '@/lib/money'
import { ConfirmButton } from '@/ui/ConfirmButton'
import { Problem } from '@/ui/Problem'
import { heading, list, primaryButton, secondaryButton, textButton } from '@/ui/styles'
import { ExpenseForm } from './ExpenseForm'
import { blankFields, fieldsOf } from './expenseFields'
import {
  useAddExpense,
  useDeleteExpense,
  useExpenses,
  useReplaceExpense,
  type Expense,
} from './useExpenses'

type Props = { groupId: number; people: People; me: number }

export function ExpensesSection({ groupId, people, me }: Props) {
  const { data, isPending, isError, error, hasNextPage, fetchNextPage, isFetchingNextPage } =
    useExpenses(groupId)
  const add = useAddExpense(groupId)
  const remove = useDeleteExpense(groupId)
  const [adding, setAdding] = useState(false)
  const [editing, setEditing] = useState<number | null>(null)

  const expenses = data?.pages.flatMap((page) => page.items) ?? []

  return (
    <section aria-labelledby="expenses-heading" className="space-y-3">
      <div className="flex items-center justify-between gap-4">
        <h3 id="expenses-heading" className={heading}>
          Expenses
        </h3>
        {!adding && (
          <button
            type="button"
            onClick={() => {
              add.reset()
              setAdding(true)
            }}
            className={primaryButton}
          >
            Add an expense
          </button>
        )}
      </div>

      {adding && (
        <ExpenseForm
          title="New expense"
          people={people.all}
          initial={blankFields(people.all, me)}
          saving={add.isPending}
          problem={add.error?.message}
          onSave={(expense) => add.mutate(expense, { onSuccess: () => setAdding(false) })}
          onCancel={() => setAdding(false)}
        />
      )}

      {isPending && <output className="text-sm text-gray-500">Loading…</output>}
      {isError && <Problem>{error.message}</Problem>}
      {remove.isError && <Problem>{remove.error.message}</Problem>}

      {data && expenses.length === 0 && !adding && (
        <p className="text-gray-600">Nothing yet. Add the first thing someone paid for.</p>
      )}

      {expenses.length > 0 && (
        <ul aria-label="Expenses" className={list}>
          {expenses.map((expense) => (
            <li key={expense.id} className="px-4 py-3">
              {editing === expense.id ? (
                <EditExpense
                  groupId={groupId}
                  expense={expense}
                  people={people}
                  onDone={() => setEditing(null)}
                />
              ) : (
                <ExpenseRow
                  expense={expense}
                  people={people}
                  me={me}
                  onEdit={() => setEditing(expense.id)}
                  onDelete={() => remove.mutate(expense.id)}
                  deleting={remove.isPending && remove.variables === expense.id}
                />
              )}
            </li>
          ))}
        </ul>
      )}

      {hasNextPage && (
        <button
          type="button"
          onClick={() => void fetchNextPage()}
          disabled={isFetchingNextPage}
          className={secondaryButton}
        >
          {isFetchingNextPage ? 'Loading…' : 'Show older expenses'}
        </button>
      )}
    </section>
  )
}

type RowProps = {
  expense: Expense
  people: People
  me: number
  onEdit: () => void
  onDelete: () => void
  deleting: boolean
}

function ExpenseRow({ expense, people, me, onEdit, onDelete, deleting }: RowProps) {
  const mine = expense.shares.find((share) => share.userId === me)
  // The form offers only current members, so saving would quietly drop anyone who has left.
  const involvesLeaver = [expense.paidBy, ...expense.shares.map((s) => s.userId)].some((id) => !people.has(id))

  return (
    <div className="space-y-2">
      <div className="flex items-start justify-between gap-4">
        <div className="min-w-0">
          <p className="font-medium break-words">{expense.description}</p>
          <p className="text-sm text-gray-500">
            {people.name(expense.paidBy)} paid · {onDay(expense.createdAt)}
          </p>
        </div>
        <div className="text-right whitespace-nowrap">
          <p className="font-medium">{rupees(expense.amount)}</p>
          <p className="text-sm text-gray-500">
            {mine ? `Your share ${rupees(mine.amount)}` : 'Not shared with you'}
          </p>
        </div>
      </div>

      <div className="flex flex-wrap items-start justify-between gap-x-6 gap-y-2">
        <details className="text-sm">
          <summary className="cursor-pointer text-gray-600">Who owes what</summary>
          <ul className="mt-2 space-y-1">
            {expense.shares.map((share) => (
              <li key={share.userId}>
                {people.name(share.userId)}: {rupees(share.amount)}
              </li>
            ))}
          </ul>
        </details>
        <div className="flex gap-4">
          {involvesLeaver ? (
            <span className="text-sm text-gray-500">Can’t be edited: includes someone who left</span>
          ) : (
            <button
              type="button"
              aria-label={`Edit ${expense.description}`}
              onClick={onEdit}
              className={textButton}
            >
              Edit
            </button>
          )}
          <ConfirmButton
            action="Delete"
            label={`Delete ${expense.description}`}
            onConfirm={onDelete}
            pending={deleting}
          />
        </div>
      </div>
    </div>
  )
}

type EditProps = { groupId: number; expense: Expense; people: People; onDone: () => void }

function EditExpense({ groupId, expense: latest, people, onDone }: EditProps) {
  // Held from when editing began. If the list refreshes underneath, saving must still send the
  // version this person was looking at, or they would overwrite a change they never saw.
  const [expense, setExpense] = useState(latest)
  const replace = useReplaceExpense(groupId, expense)
  const { refetch, isFetching } = useExpenses(groupId)
  const conflict = replace.error instanceof ApiError && replace.error.status === 409

  async function startAgain() {
    const { data } = await refetch()
    const theirs = data?.pages.flatMap((page) => page.items).find((item) => item.id === expense.id)
    replace.reset()
    if (theirs) setExpense(theirs)
    else onDone()
  }

  return (
    <ExpenseForm
      // Their version is a different starting point, so the form begins again from it.
      key={expense.version}
      title={`Edit ${expense.description}`}
      people={people.all}
      initial={fieldsOf(expense, people.all)}
      saving={replace.isPending}
      problem={
        conflict ? (
          <div className="space-y-2">
            <p>Someone else changed this expense while you were editing, so nothing was saved.</p>
            <button
              type="button"
              onClick={() => void startAgain()}
              disabled={isFetching}
              className={textButton}
            >
              {isFetching ? 'Loading…' : 'Load their version and start again'}
            </button>
          </div>
        ) : (
          replace.error?.message
        )
      }
      onSave={(replacement) => replace.mutate(replacement, { onSuccess: onDone })}
      onCancel={onDone}
    />
  )
}
