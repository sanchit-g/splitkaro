import { useState } from 'react'
import { Link, Navigate } from 'react-router'
import { ActivityFeed } from '@/features/activity/ActivityFeed'
import { AppHeader } from '@/features/auth/AppHeader'
import { takePendingInvite } from '@/features/groups/pendingInvite'

export function HomePage() {
  // Read once, on the first render: taking it also clears it, so a resumed join
  // happens exactly once even if this component renders again.
  const [pendingInvite] = useState(takePendingInvite)

  if (pendingInvite) {
    return <Navigate to={`/join/${pendingInvite}`} replace />
  }

  return (
    <main className="mx-auto flex min-h-screen max-w-2xl flex-col gap-8 p-6">
      <AppHeader />

      <section className="space-y-3">
        <h2 className="text-lg font-medium">Welcome back</h2>
        <p className="text-gray-600">Open a group to add an expense or settle up.</p>
        <Link
          to="/groups"
          className="inline-block rounded-md bg-gray-900 px-4 py-2 text-sm font-medium text-white transition hover:bg-gray-700"
        >
          Your groups
        </Link>
      </section>

      <section className="space-y-3">
        <h2 className="text-lg font-medium">Recent activity</h2>
        <ActivityFeed />
      </section>
    </main>
  )
}
