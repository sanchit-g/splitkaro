import { Link, useParams } from 'react-router'
import { ActivityFeed } from '@/features/activity/ActivityFeed'
import { AppHeader } from '@/features/auth/AppHeader'
import { useGroup } from '@/features/groups/useGroups'

/** Everything that has happened in one group: who added, changed and deleted what. */
export function GroupActivityPage() {
  const groupId = Number(useParams().id)
  const { data: group } = useGroup(groupId)

  return (
    <main className="mx-auto flex min-h-screen max-w-2xl flex-col gap-8 p-6">
      <AppHeader />
      <section className="space-y-4">
        <Link to={`/groups/${groupId}`} className="text-sm text-gray-500 underline">
          ← {group?.name ?? 'Back to the group'}
        </Link>
        <h2 className="text-xl font-semibold">Activity</h2>
        <ActivityFeed groupId={groupId} />
      </section>
    </main>
  )
}
