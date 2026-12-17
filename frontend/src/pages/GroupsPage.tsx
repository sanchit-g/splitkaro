import { useState } from 'react'
import { Link } from 'react-router'
import { AppHeader } from '@/features/auth/AppHeader'
import { useCreateGroup, useGroups } from '@/features/groups/useGroups'

export function GroupsPage() {
  const { data: groups, isPending, isError } = useGroups()
  const createGroup = useCreateGroup()
  const [name, setName] = useState('')

  function submit(event: React.FormEvent) {
    event.preventDefault()
    const trimmed = name.trim()
    if (!trimmed) return
    createGroup.mutate(trimmed, { onSuccess: () => setName('') })
  }

  return (
    <main className="mx-auto flex min-h-screen max-w-2xl flex-col gap-8 p-6">
      <AppHeader />

      <section className="space-y-4">
        <h2 className="text-lg font-medium">Your groups</h2>

        <form onSubmit={submit} className="flex gap-2">
          <label htmlFor="group-name" className="sr-only">
            New group name
          </label>
          <input
            id="group-name"
            value={name}
            onChange={(event) => setName(event.target.value)}
            maxLength={100}
            placeholder="Goa Trip"
            className="flex-1 rounded-md border border-gray-300 px-3 py-2 text-sm"
          />
          <button
            type="submit"
            disabled={createGroup.isPending || !name.trim()}
            className="rounded-md bg-gray-900 px-4 py-2 text-sm font-medium text-white transition hover:bg-gray-700 disabled:opacity-50"
          >
            {createGroup.isPending ? 'Creating…' : 'Create'}
          </button>
        </form>

        {createGroup.isError && (
          <p role="alert" className="rounded-md bg-red-50 px-3 py-2 text-sm text-red-800">
            {createGroup.error.message}
          </p>
        )}

        {isPending && <output className="text-sm text-gray-500">Loading…</output>}

        {isError && (
          <p role="alert" className="rounded-md bg-red-50 px-3 py-2 text-sm text-red-800">
            Could not load your groups. Check your connection and try again.
          </p>
        )}

        {groups && groups.length === 0 && (
          <p className="text-gray-600">
            No groups yet. Create one above, then invite the people you share expenses with.
          </p>
        )}

        {groups && groups.length > 0 && (
          <ul className="divide-y divide-gray-200 rounded-md border border-gray-200">
            {groups.map((group) => (
              <li key={group.id}>
                <Link
                  to={`/groups/${group.id}`}
                  className="flex items-center justify-between gap-4 px-4 py-3 transition hover:bg-gray-50"
                >
                  <span className="font-medium">{group.name}</span>
                  <span className="text-sm text-gray-500">
                    {group.memberCount === 1 ? '1 member' : `${group.memberCount} members`}
                  </span>
                </Link>
              </li>
            ))}
          </ul>
        )}
      </section>
    </main>
  )
}
