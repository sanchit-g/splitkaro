import { useState } from 'react'
import type { People } from '@/features/groups/people'
import { onDay } from '@/lib/dates'
import { isNegative, isZero, rupees, toHundredths, unsigned } from '@/lib/money'
import { ConfirmButton } from '@/ui/ConfirmButton'
import { Problem } from '@/ui/Problem'
import { field, heading, list, primaryButton, secondaryButton, textButton } from '@/ui/styles'
import {
  useBalances,
  useDeletePayment,
  useRecordPayment,
  useSettlements,
  type GroupBalances,
} from './useBalances'

type Props = { groupId: number; people: People; me: number }

export function BalancesSection({ groupId, people, me }: Props) {
  const { data, isPending, isError, error } = useBalances(groupId)
  const record = useRecordPayment(groupId)
  const [recording, setRecording] = useState(false)

  const settled = data?.balances.every((balance) => isZero(balance.net)) ?? false

  return (
    <section aria-labelledby="balances-heading" className="space-y-3">
      <h3 id="balances-heading" className={heading}>
        Balances
      </h3>

      {isPending && <output className="text-sm text-gray-500">Loading…</output>}
      {isError && <Problem>{error.message}</Problem>}

      {settled && <p className="text-gray-600">Everyone is settled up.</p>}

      {data && !settled && (
        <>
          <ul aria-label="Balances" className={list}>
            {data.balances.map((balance) => (
              <BalanceRow key={balance.userId} balance={balance} people={people} />
            ))}
          </ul>

          <div className="space-y-2 rounded-md bg-gray-50 p-4">
            <h4 className="text-sm font-medium">To settle everyone up</h4>
            <ul aria-label="Suggested payments" className="space-y-2">
              {data.payments.map((payment) => (
                <li
                  key={`${payment.fromUserId}-${payment.toUserId}`}
                  className="flex flex-wrap items-center justify-between gap-2 text-sm"
                >
                  <span>
                    {people.name(payment.fromUserId)} {people.isMe(payment.fromUserId) ? 'pay' : 'pays'}{' '}
                    {people.nameWithin(payment.toUserId)}{' '}
                    <strong className="font-medium">{rupees(payment.amount)}</strong>
                  </span>
                  <button
                    type="button"
                    aria-label={`Mark as paid: ${people.name(payment.fromUserId)} to ${people.nameWithin(payment.toUserId)}`}
                    onClick={() => record.mutate(payment)}
                    disabled={record.isPending}
                    className={textButton}
                  >
                    Mark as paid
                  </button>
                </li>
              ))}
            </ul>
          </div>
        </>
      )}

      {record.isError && <Problem>{record.error.message}</Problem>}

      {recording ? (
        <PaymentForm
          people={people}
          me={me}
          saving={record.isPending}
          onSave={(payment) => record.mutate(payment, { onSuccess: () => setRecording(false) })}
          onCancel={() => setRecording(false)}
        />
      ) : (
        people.all.length > 1 && (
          <button
            type="button"
            onClick={() => {
              record.reset()
              setRecording(true)
            }}
            className={secondaryButton}
          >
            Record a payment
          </button>
        )
      )}

      <PaymentHistory groupId={groupId} people={people} />
    </section>
  )
}

function BalanceRow({ balance, people }: { balance: GroupBalances['balances'][number]; people: People }) {
  const { userId, net } = balance
  const me = people.isMe(userId)
  return (
    <li className="flex items-center justify-between gap-4 px-4 py-3">
      <span className="font-medium">{people.name(userId)}</span>
      {isZero(net) ? (
        <span className="text-sm text-gray-500">settled up</span>
      ) : isNegative(net) ? (
        <span className="text-sm text-red-700">
          {me ? 'owe' : 'owes'} {rupees(unsigned(net))}
        </span>
      ) : (
        <span className="text-sm text-green-700">
          {me ? 'get back' : 'gets back'} {rupees(net)}
        </span>
      )}
    </li>
  )
}

type PaymentFormProps = {
  people: People
  me: number
  saving: boolean
  onSave: (payment: { fromUserId: number; toUserId: number; amount: string }) => void
  onCancel: () => void
}

/** For any amount: part of a debt, or rounded up. The suggestions cover the exact ones. */
function PaymentForm({ people, me, saving, onSave, onCancel }: PaymentFormProps) {
  const [from, setFrom] = useState(me)
  const [to, setTo] = useState(() => people.all.find((person) => person.id !== me)?.id ?? me)
  const [amount, setAmount] = useState('')
  const [problem, setProblem] = useState<string | null>(null)

  function submit(event: React.FormEvent) {
    event.preventDefault()
    if (from === to) return setProblem('Choose two different people')
    if (!toHundredths(amount)) return setProblem('Enter an amount, such as 250 or 99.50')
    setProblem(null)
    onSave({ fromUserId: from, toUserId: to, amount: amount.trim() })
  }

  const options = people.all.map((person) => (
    <option key={person.id} value={person.id}>
      {person.name}
    </option>
  ))

  return (
    <form
      noValidate
      aria-label="Record a payment"
      onSubmit={submit}
      className="space-y-4 rounded-md border border-gray-300 bg-gray-50 p-4"
    >
      <p className="text-sm text-gray-600">
        For money already handed over, by cash or UPI. SplitKaro does not move any.
      </p>
      <div className="grid gap-4 sm:grid-cols-3">
        <label className="space-y-1 text-sm font-medium">
          Who paid
          <select value={from} onChange={(e) => setFrom(Number(e.target.value))} className={`${field} font-normal`}>
            {options}
          </select>
        </label>
        <label className="space-y-1 text-sm font-medium">
          Who received it
          <select value={to} onChange={(e) => setTo(Number(e.target.value))} className={`${field} font-normal`}>
            {options}
          </select>
        </label>
        <label className="space-y-1 text-sm font-medium">
          Amount (₹)
          <input
            value={amount}
            onChange={(e) => setAmount(e.target.value)}
            inputMode="decimal"
            placeholder="0.00"
            className={`${field} font-normal`}
          />
        </label>
      </div>
      {problem && (
        <p role="alert" className="text-sm text-red-800">
          {problem}
        </p>
      )}
      <div className="flex gap-2">
        <button type="submit" disabled={saving} className={primaryButton}>
          {saving ? 'Saving…' : 'Record payment'}
        </button>
        <button type="button" onClick={onCancel} className={secondaryButton}>
          Cancel
        </button>
      </div>
    </form>
  )
}

function PaymentHistory({ groupId, people }: { groupId: number; people: People }) {
  const { data, isError, error, hasNextPage, fetchNextPage, isFetchingNextPage } = useSettlements(groupId)
  const remove = useDeletePayment(groupId)
  const payments = data?.pages.flatMap((page) => page.items) ?? []

  if (isError) return <Problem>{error.message}</Problem>
  if (payments.length === 0) return null

  return (
    <details className="text-sm">
      <summary className="cursor-pointer text-gray-600">Payments recorded</summary>
      {remove.isError && <Problem>{remove.error.message}</Problem>}
      <ul aria-label="Payments recorded" className="mt-2 space-y-2">
        {payments.map((payment) => (
          <li key={payment.id} className="flex flex-wrap items-center justify-between gap-2">
            <span>
              {people.name(payment.fromUserId)} paid {people.nameWithin(payment.toUserId)}{' '}
              {rupees(payment.amount)} · {onDay(payment.recordedAt)}
            </span>
            <ConfirmButton
              action="Delete"
              label={`Delete payment of ${rupees(payment.amount)} from ${people.name(payment.fromUserId)}`}
              onConfirm={() => remove.mutate(payment.id)}
              pending={remove.isPending && remove.variables === payment.id}
            />
          </li>
        ))}
      </ul>
      {hasNextPage && (
        <button
          type="button"
          onClick={() => void fetchNextPage()}
          disabled={isFetchingNextPage}
          className={`${textButton} mt-2`}
        >
          {isFetchingNextPage ? 'Loading…' : 'Show older payments'}
        </button>
      )}
    </details>
  )
}
