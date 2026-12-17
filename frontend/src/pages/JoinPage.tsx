import { useNavigate, useParams } from 'react-router'
import { useCurrentUser, startGoogleSignIn } from '@/features/auth/useCurrentUser'
import { rememberPendingInvite } from '@/features/groups/pendingInvite'
import { useAcceptInvite, useInvitePreview } from '@/features/groups/useInvite'

/**
 * What an invite link opens.
 *
 * Public on purpose: somebody who has never used the app should see which group they were
 * invited to before being asked to sign in to anything.
 */
export function JoinPage() {
  const { token = '' } = useParams()
  const navigate = useNavigate()

  const { data: user, isPending: checkingUser } = useCurrentUser()
  const { data: preview, isPending, isError, error } = useInvitePreview(token)
  const accept = useAcceptInvite()

  function join() {
    accept.mutate(token, {
      onSuccess: (group) => void navigate(`/groups/${group.id}`, { replace: true }),
    })
  }

  function signInThenJoin() {
    // Sign-in leaves the app, so the token goes somewhere that survives the round trip.
    rememberPendingInvite(token)
    startGoogleSignIn()
  }

  if (isPending || checkingUser) {
    return <Shell><output className="text-gray-500">Loading…</output></Shell>
  }

  if (isError) {
    return (
      <Shell>
        <h1 className="text-xl font-semibold">This link does not work</h1>
        <p role="alert" className="text-gray-600">
          {error.message} Ask whoever invited you for a new one.
        </p>
      </Shell>
    )
  }

  return (
    <Shell>
      <h1 className="text-xl font-semibold">You have been invited</h1>
      <p className="text-gray-600">
        <span className="font-medium text-gray-900">{preview.groupName}</span> has{' '}
        {preview.memberCount === 1 ? '1 member' : `${preview.memberCount} members`}.
      </p>

      {user ? (
        <>
          <button
            type="button"
            onClick={join}
            disabled={accept.isPending}
            className="rounded-md bg-gray-900 px-4 py-2 text-sm font-medium text-white transition hover:bg-gray-700 disabled:opacity-50"
          >
            {accept.isPending ? 'Joining…' : `Join ${preview.groupName}`}
          </button>
          {accept.isError && (
            <p role="alert" className="rounded-md bg-red-50 px-3 py-2 text-sm text-red-800">
              {accept.error.message}
            </p>
          )}
        </>
      ) : (
        <button
          type="button"
          onClick={signInThenJoin}
          className="rounded-md bg-gray-900 px-4 py-2 text-sm font-medium text-white transition hover:bg-gray-700"
        >
          Sign in with Google to join
        </button>
      )}
    </Shell>
  )
}

function Shell({ children }: { children: React.ReactNode }) {
  return (
    <main className="mx-auto flex min-h-screen max-w-md flex-col items-start justify-center gap-4 p-6">
      {children}
    </main>
  )
}
