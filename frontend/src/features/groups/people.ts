import type { Member } from './useGroups'

export type Person = { id: number; name: string }

/** Turns user ids into names as the reader should see them: themselves as "You". */
export function peopleOf(members: Member[] | undefined, me: number | undefined) {
  const people: Person[] = (members ?? []).map((member) => ({
    id: member.id as number,
    name: member.id === me ? 'You' : (member.name as string),
  }))
  const names = new Map(people.map((person) => [person.id, person.name]))
  return {
    all: people,
    has: (id: number) => names.has(id),
    /** Someone can leave a group they once shared expenses with. */
    name: (id: number) => names.get(id) ?? 'Someone who left',
    /** The same name inside a sentence: "paid by you". */
    nameWithin: (id: number) => (id === me ? 'you' : (names.get(id) ?? 'someone who left')),
    isMe: (id: number) => id === me,
  }
}

export type People = ReturnType<typeof peopleOf>
