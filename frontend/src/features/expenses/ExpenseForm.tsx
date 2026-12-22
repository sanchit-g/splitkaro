import { zodResolver } from '@hookform/resolvers/zod'
import { useId } from 'react'
import { useForm, useWatch } from 'react-hook-form'
import type { Person } from '@/features/groups/people'
import { Problem } from '@/ui/Problem'
import { field, primaryButton, secondaryButton } from '@/ui/styles'
import { SPLITS, expenseFields, remaining, toRequest, type ExpenseFields } from './expenseFields'
import type { NewExpense } from './useExpenses'

type Props = {
  title: string
  people: Person[]
  initial: ExpenseFields
  saving: boolean
  /** What went wrong with the last attempt, if anything did. */
  problem?: React.ReactNode
  onSave: (expense: NewExpense) => void
  onCancel: () => void
}

/** Adds or edits an expense. Which of the two is the caller's business. */
export function ExpenseForm({ title, people, initial, saving, problem, onSave, onCancel }: Props) {
  const id = useId()
  const {
    register,
    handleSubmit,
    control,
    formState: { errors },
  } = useForm<ExpenseFields>({ resolver: zodResolver(expenseFields), defaultValues: initial })

  const current = useWatch({ control }) as ExpenseFields
  const split = SPLITS[current.splitType]
  const left = remaining(current)
  // An array-level message sits on `root` when React Hook Form also tracks the rows.
  const peopleProblem = errors.people?.message ?? errors.people?.root?.message

  return (
    <form
      noValidate
      aria-label={title}
      onSubmit={handleSubmit((fields) => onSave(toRequest(fields)))}
      className="space-y-4 rounded-md border border-gray-300 bg-gray-50 p-4"
    >
      <h4 className="font-medium">{title}</h4>

      <Labelled label="What was it for?" htmlFor={`${id}-description`} error={errors.description?.message}>
        <input
          id={`${id}-description`}
          {...register('description')}
          placeholder="Dinner"
          maxLength={200}
          aria-invalid={!!errors.description}
          className={field}
        />
      </Labelled>

      <div className="grid gap-4 sm:grid-cols-2">
        <Labelled label="Amount (₹)" htmlFor={`${id}-amount`} error={errors.amount?.message}>
          <input
            id={`${id}-amount`}
            {...register('amount')}
            inputMode="decimal"
            placeholder="0.00"
            aria-invalid={!!errors.amount}
            className={field}
          />
        </Labelled>
        <Labelled label="Paid by" htmlFor={`${id}-payer`}>
          <select id={`${id}-payer`} {...register('paidBy')} className={field}>
            {people.map((person) => (
              <option key={person.id} value={person.id}>
                {person.name}
              </option>
            ))}
          </select>
        </Labelled>
      </div>

      <Labelled label="Split" htmlFor={`${id}-split`}>
        <select id={`${id}-split`} {...register('splitType')} className={field}>
          {Object.entries(SPLITS).map(([type, { label }]) => (
            <option key={type} value={type}>
              {label}
            </option>
          ))}
        </select>
      </Labelled>

      <fieldset className="space-y-2">
        <legend className="mb-1 text-sm font-medium">Between</legend>
        {people.map((person, row) => (
          <div key={person.id} className="flex min-h-10 items-center gap-3">
            <label className="flex flex-1 items-center gap-2 text-sm">
              <input type="checkbox" {...register(`people.${row}.included`)} className="size-4" />
              {person.name}
            </label>
            {split.unit && current.people[row]?.included && (
              <span className="flex items-center gap-2 text-sm text-gray-600">
                {split.unit === '₹' && '₹'}
                <input
                  {...register(`people.${row}.value`)}
                  aria-label={`${person.name}: ${split.unit}`}
                  inputMode="decimal"
                  className={`${field} max-w-28 text-right`}
                />
                {split.unit !== '₹' && split.unit}
              </span>
            )}
          </div>
        ))}
        {left && <output className="block text-sm text-gray-600">{left}</output>}
        {peopleProblem && (
          <p role="alert" className="text-sm text-red-800">
            {peopleProblem}
          </p>
        )}
      </fieldset>

      {problem && <Problem>{problem}</Problem>}

      <div className="flex gap-2">
        <button type="submit" disabled={saving} className={primaryButton}>
          {saving ? 'Saving…' : 'Save'}
        </button>
        <button type="button" onClick={onCancel} className={secondaryButton}>
          Cancel
        </button>
      </div>
    </form>
  )
}

function Labelled(props: { label: string; htmlFor: string; error?: string; children: React.ReactNode }) {
  return (
    <div className="space-y-1">
      <label htmlFor={props.htmlFor} className="text-sm font-medium">
        {props.label}
      </label>
      {props.children}
      {props.error && (
        <p role="alert" className="text-sm text-red-800">
          {props.error}
        </p>
      )}
    </div>
  )
}
