import { Link } from 'react-router'
import { useCurrentUser } from '@/features/auth/useCurrentUser'
import { atTime } from '@/lib/dates'
import { Problem } from '@/ui/Problem'
import { list, secondaryButton } from '@/ui/styles'
import { sentence } from './sentences'
import { useActivity } from './useActivity'

/** Newest first. Without a group it covers them all, and says which group each entry is from. */
export function ActivityFeed({ groupId }: { groupId?: number }) {
  const { data: user } = useCurrentUser()
  const { data, isPending, isError, error, hasNextPage, fetchNextPage, isFetchingNextPage } =
    useActivity(groupId)
  const entries = data?.pages.flatMap((page) => page.items) ?? []

  if (isPending) return <output className="text-sm text-gray-500">Loading…</output>
  if (isError) return <Problem>{error.message}</Problem>
  if (entries.length === 0) return <p className="text-gray-600">Nothing has happened yet.</p>

  return (
    <div className="space-y-3">
      <ul aria-label="Activity" className={list}>
        {entries.map((entry) => (
          <li key={entry.id} className="px-4 py-3">
            <p className="break-words">
              <span className="font-medium">{entry.actor.id === user?.id ? 'You' : entry.actor.name}</span>{' '}
              {sentence(entry, user?.id)}
            </p>
            <p className="text-sm text-gray-500">
              {groupId === undefined && (
                <>
                  <Link to={`/groups/${entry.groupId}`} className="underline">
                    {entry.groupName}
                  </Link>
                  {' · '}
                </>
              )}
              <time dateTime={entry.at}>{atTime(entry.at)}</time>
            </p>
          </li>
        ))}
      </ul>
      {hasNextPage && (
        <button
          type="button"
          onClick={() => void fetchNextPage()}
          disabled={isFetchingNextPage}
          className={secondaryButton}
        >
          {isFetchingNextPage ? 'Loading…' : 'Show older activity'}
        </button>
      )}
    </div>
  )
}
