import type { Complete } from '@/lib/api/complete'
import type { components } from '@/lib/api/schema'
import { rupees } from '@/lib/money'

type Schemas = components['schemas']
type Person = Complete<Schemas['UserRef']>
type ExpenseEvent = Complete<Schemas['ExpenseEventResponse']>
type PaymentEvent = Complete<Schemas['SettlementEventResponse']>

/** The API sends the facts; which facts depends on the type. */
type Details = {
  GROUP_CREATED: Complete<Schemas['GroupCreatedResponse']>
  GROUP_RENAMED: Complete<Schemas['GroupRenamedResponse']>
  MEMBER_JOINED: unknown
  MEMBER_LEFT: unknown
  MEMBER_REMOVED: Complete<Schemas['MemberRemovedResponse']>
  EXPENSE_ADDED: ExpenseEvent
  EXPENSE_UPDATED: Complete<Schemas['ExpenseUpdatedResponse']>
  EXPENSE_DELETED: ExpenseEvent
  SETTLEMENT_RECORDED: PaymentEvent
  SETTLEMENT_DELETED: PaymentEvent
}

type Common = { id: number; groupId: number; groupName: string; actor: Person; at: string }

export type Entry = { [Type in keyof Details]: Common & { type: Type; details: Details[Type] } }[keyof Details]

/** What happened, as a sentence that follows the actor's name. */
export function sentence(entry: Entry, me: number | undefined): string {
  const who = (person: Person) => (person.id === me ? 'you' : person.name)
  const payment = ({ from, to, amount }: PaymentEvent) => {
    const whose = from.id === me ? 'your' : from.id === entry.actor.id ? 'their' : `${from.name}’s`
    return `${whose} payment of ${rupees(amount)} to ${who(to)}`
  }

  switch (entry.type) {
    case 'GROUP_CREATED':
      return `created the group “${entry.details.name}”`
    case 'GROUP_RENAMED':
      return `renamed the group from “${entry.details.from}” to “${entry.details.to}”`
    case 'MEMBER_JOINED':
      return 'joined'
    case 'MEMBER_LEFT':
      return 'left'
    case 'MEMBER_REMOVED':
      return `removed ${who(entry.details.member)}`
    case 'EXPENSE_ADDED':
      return `added ${entry.details.expense.description} (${rupees(entry.details.expense.amount)})`
    case 'EXPENSE_DELETED':
      return `deleted ${entry.details.expense.description} (${rupees(entry.details.expense.amount)})`
    case 'EXPENSE_UPDATED':
      return `changed ${entry.details.before.description}: ${changes(entry.details, who)}`
    case 'SETTLEMENT_RECORDED':
      return `recorded ${payment(entry.details)}`
    case 'SETTLEMENT_DELETED':
      return `deleted ${payment(entry.details)}`
    default:
      // A type the server gained after this page was loaded.
      return 'did something this version of the app cannot describe yet'
  }
}

function changes(
  { before, after, sharesChanged }: Details['EXPENSE_UPDATED'],
  who: (person: Person) => string,
): string {
  const parts: string[] = []
  if (before.description !== after.description) parts.push(`now called ${after.description}`)
  if (before.amount !== after.amount) parts.push(`${rupees(before.amount)} to ${rupees(after.amount)}`)
  if (before.paidBy.id !== after.paidBy.id) parts.push(`now paid by ${who(after.paidBy)}`)
  // A new amount changes the shares by itself, so say this only when it is news.
  if (sharesChanged && before.amount === after.amount) parts.push('split differently')
  return parts.join(', ') || 'saved without changes'
}
