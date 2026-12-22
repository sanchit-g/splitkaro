import { z } from 'zod'
import { fromHundredths, toHundredths } from '@/lib/money'
import type { Expense, NewExpense, SplitType } from './useExpenses'
import type { Person } from '@/features/groups/people'

export const SPLITS: Record<SplitType, { label: string; unit: string }> = {
  EQUAL: { label: 'Equally', unit: '' },
  EXACT: { label: 'By exact amounts', unit: '₹' },
  PERCENTAGE: { label: 'By percentage', unit: '%' },
  SHARES: { label: 'By shares, such as 2 : 1', unit: 'shares' },
}

const FULL_PERCENTAGE = 100_00

/**
 * Catches what can be caught while typing. The server checks all of it again and works out
 * the shares; nothing here decides who owes what.
 */
export const expenseFields = z
  .object({
    description: z.string().trim().min(1, 'Say what it was for').max(200, 'Keep it under 200 characters'),
    amount: z.string().refine((text) => (toHundredths(text) ?? 0) > 0, 'Enter an amount, such as 250 or 99.50'),
    paidBy: z.string(),
    splitType: z.enum(['EQUAL', 'EXACT', 'PERCENTAGE', 'SHARES']),
    people: z.array(z.object({ userId: z.number(), included: z.boolean(), value: z.string() })),
  })
  .superRefine((fields, context) => {
    const problem = splitProblem(fields)
    if (problem) context.addIssue({ code: 'custom', path: ['people'], message: problem })
  })

export type ExpenseFields = z.infer<typeof expenseFields>

function splitProblem({ splitType, people, amount }: ExpenseFields): string | null {
  const included = people.filter((person) => person.included)
  if (included.length === 0) return 'Choose at least one person'
  if (splitType === 'EQUAL') return null

  const values = included.map((person) => toHundredths(person.value))
  if (values.includes(null)) return 'Fill in a number for everyone who is included'

  const total = sum(values)
  if (splitType === 'SHARES') return total > 0 ? null : 'Someone needs at least one share'
  if (splitType === 'PERCENTAGE') {
    return total === FULL_PERCENTAGE ? null : `The percentages add up to ${fromHundredths(total)}, not 100`
  }
  const target = toHundredths(amount)
  return target === null || total === target
    ? null
    : `The amounts add up to ₹${fromHundredths(total)}, not ₹${fromHundredths(target)}`
}

/** How much is still to be given out, while the numbers are being filled in. */
export function remaining({ splitType, people, amount }: ExpenseFields): string | null {
  if (splitType === 'EQUAL' || splitType === 'SHARES') return null
  const target = splitType === 'PERCENTAGE' ? FULL_PERCENTAGE : toHundredths(amount)
  if (target === null) return null

  const left = target - sum(people.filter((p) => p.included).map((p) => toHundredths(p.value)))
  if (left === 0) return 'All given out'
  const size = fromHundredths(Math.abs(left))
  const quantity = splitType === 'PERCENTAGE' ? `${size}%` : `₹${size}`
  return left > 0 ? `${quantity} left to give out` : `${quantity} too much`
}

const sum = (values: (number | null)[]) => values.reduce<number>((total, value) => total + (value ?? 0), 0)

export function blankFields(people: Person[], me: number): ExpenseFields {
  return {
    description: '',
    amount: '',
    paidBy: String(me),
    splitType: 'EQUAL',
    people: people.map(({ id }) => ({ userId: id, included: true, value: '' })),
  }
}

/** Shows what the person entered ("40%"), not what it came to. */
export function fieldsOf(expense: Expense, people: Person[]): ExpenseFields {
  const entered = new Map(expense.shares.map((share) => [share.userId, share.value as string | null]))
  return {
    description: expense.description,
    amount: expense.amount,
    paidBy: String(expense.paidBy),
    splitType: expense.splitType,
    people: people.map(({ id }) => ({
      userId: id,
      included: entered.has(id),
      value: entered.get(id) ?? '',
    })),
  }
}

export function toRequest(fields: ExpenseFields): NewExpense {
  return {
    description: fields.description,
    amount: fields.amount.trim(),
    paidBy: Number(fields.paidBy),
    splitType: fields.splitType,
    participants: fields.people
      .filter((person) => person.included)
      .map((person) =>
        fields.splitType === 'EQUAL'
          ? { userId: person.userId }
          : { userId: person.userId, value: person.value.trim() },
      ),
  }
}
