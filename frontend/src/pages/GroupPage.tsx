import { useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router'
import { AppHeader } from '@/features/auth/AppHeader'
import { useCurrentUser } from '@/features/auth/useCurrentUser'
import { BalancesSection } from '@/features/balances/BalancesSection'
import { ExpensesSection } from '@/features/expenses/ExpensesSection'
import { peopleOf } from '@/features/groups/people'
import { inviteUrl, useIssueInviteLink, useRevokeInvite } from '@/features/groups/useInvite'
import { useGroup, useLeaveGroup, useRemoveMember } from '@/features/groups/useGroups'

export function GroupPage() {
  const { id } = useParams()
  const groupId = Number(id)
  const navigate = useNavigate()

  const { data: user } = useCurrentUser()
  const { data: group, isPending, isError, error } = useGroup(groupId)
  const leave = useLeaveGroup(groupId)
  const removeMember = useRemoveMember(groupId)
  const issueLink = useIssueInviteLink(groupId)
  const revokeLink = useRevokeInvite(groupId)

  const [link, setLink] = useState<string | null>(null)
  const [copied, setCopied] = useState(false)

  const isCreator = group?.createdBy !== undefined && group.createdBy === user?.id

  function createLink() {
    issueLink.mutate(undefined, {
      onSuccess: (token) => {
        setLink(inviteUrl(token))
        setCopied(false)
      },
    })
  }

  async function copyLink() {
    if (!link) return
    try {
      await navigator.clipboard.writeText(link)
      setCopied(true)
    } catch {
      // Some browsers refuse without a gesture they recognise. The link is on screen
      // to select by hand, so there is nothing to recover from.
    }
  }

  if (isPending) {
    return <Shell><output className="text-sm text-gray-500">Loading…</output></Shell>
  }

  if (isError) {
    return (
      <Shell>
        <div role="alert" className="space-y-2">
          <h2 className="text-lg font-medium">Group not found</h2>
          <p className="text-gray-600">{error.message}</p>
          <Link to="/groups" className="text-sm underline">
            Back to your groups
          </Link>
        </div>
      </Shell>
    )
  }

  const people = peopleOf(group.members, user?.id)

  return (
    <Shell>
      <section className="space-y-2">
        <Link to="/groups" className="text-sm text-gray-500 underline">
          ← Your groups
        </Link>
        <div className="flex items-baseline justify-between gap-4">
          <h2 className="text-xl font-semibold">{group.name}</h2>
          <Link to={`/groups/${groupId}/activity`} className="text-sm underline">
            Activity
          </Link>
        </div>
      </section>

      {user?.id !== undefined && (
        <>
          <BalancesSection groupId={groupId} people={people} me={user.id} />
          <ExpensesSection groupId={groupId} people={people} me={user.id} />
        </>
      )}

      <section className="space-y-3">
        <h3 className="text-sm font-medium tracking-wide text-gray-500 uppercase">Members</h3>
        <ul
          aria-label="Members"
          className="divide-y divide-gray-200 rounded-md border border-gray-200"
        >
          {group.members?.map((member) => (
            <li key={member.id} className="flex items-center gap-3 px-4 py-3">
              {member.avatarUrl && (
                <img
                  src={member.avatarUrl}
                  alt=""
                  className="size-8 rounded-full"
                  referrerPolicy="no-referrer"
                />
              )}
              <span className="flex-1">
                <span className="font-medium">{member.name}</span>
                {member.id === group.createdBy && (
                  <span className="ml-2 text-xs text-gray-500">creator</span>
                )}
              </span>
              {isCreator && member.id !== group.createdBy && member.id !== undefined && (
                <button
                  type="button"
                  onClick={() => removeMember.mutate(member.id as number)}
                  disabled={removeMember.isPending}
                  className="text-sm text-red-700 underline disabled:opacity-50"
                >
                  Remove
                </button>
              )}
            </li>
          ))}
        </ul>
        {removeMember.isError && (
          <p role="alert" className="text-sm text-red-800">
            {removeMember.error.message}
          </p>
        )}
      </section>

      <section className="space-y-3">
        <h3 className="text-sm font-medium tracking-wide text-gray-500 uppercase">Invite</h3>
        <p className="text-sm text-gray-600">
          Anyone with the link can join this group. Creating a link retires the previous one,
          and a link cannot be shown again after you leave this page.
        </p>

        <div className="flex flex-wrap gap-2">
          <button
            type="button"
            onClick={createLink}
            disabled={issueLink.isPending}
            className="rounded-md bg-gray-900 px-4 py-2 text-sm font-medium text-white transition hover:bg-gray-700 disabled:opacity-50"
          >
            {issueLink.isPending ? 'Creating…' : link ? 'Create a new link' : 'Create invite link'}
          </button>
          <button
            type="button"
            onClick={() => revokeLink.mutate(undefined, { onSuccess: () => setLink(null) })}
            disabled={revokeLink.isPending}
            className="rounded-md border border-gray-300 px-4 py-2 text-sm transition hover:bg-gray-50 disabled:opacity-50"
          >
            {revokeLink.isPending ? 'Retiring…' : 'Retire current link'}
          </button>
        </div>

        {link && (
          <div className="flex flex-wrap items-center gap-2 rounded-md bg-gray-50 p-3">
            <code className="flex-1 text-xs break-all">{link}</code>
            <button
              type="button"
              onClick={copyLink}
              className="rounded-md border border-gray-300 bg-white px-3 py-1.5 text-sm transition hover:bg-gray-50"
            >
              {copied ? 'Copied' : 'Copy'}
            </button>
          </div>
        )}

        {issueLink.isError && (
          <p role="alert" className="text-sm text-red-800">
            {issueLink.error.message}
          </p>
        )}
      </section>

      {!isCreator && (
        <section className="space-y-2 border-t border-gray-200 pt-4">
          <button
            type="button"
            onClick={() => leave.mutate(undefined, { onSuccess: () => void navigate('/groups') })}
            disabled={leave.isPending}
            className="text-sm text-red-700 underline disabled:opacity-50"
          >
            {leave.isPending ? 'Leaving…' : 'Leave this group'}
          </button>
          {leave.isError && (
            <p role="alert" className="text-sm text-red-800">
              {leave.error.message}
            </p>
          )}
        </section>
      )}
    </Shell>
  )
}

function Shell({ children }: { children: React.ReactNode }) {
  return (
    <main className="mx-auto flex min-h-screen max-w-2xl flex-col gap-8 p-6">
      <AppHeader />
      {children}
    </main>
  )
}
