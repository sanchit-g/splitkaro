import { Link } from 'react-router'
import { useCurrentUser, useSignOut } from './useCurrentUser'

/** The bar at the top of every signed-in page: who you are, and the way out. */
export function AppHeader() {
  const { data: user } = useCurrentUser()
  const signOut = useSignOut()

  return (
    <>
      <header className="flex items-center justify-between gap-4 border-b border-gray-200 pb-4">
        <Link to="/" className="text-2xl font-semibold tracking-tight">
          SplitKaro
        </Link>

        <div className="flex items-center gap-3">
          {user?.avatarUrl && (
            <img
              src={user.avatarUrl}
              alt=""
              className="size-8 rounded-full"
              referrerPolicy="no-referrer"
            />
          )}
          <span className="text-sm text-gray-700">{user?.name}</span>
          <button
            type="button"
            onClick={() => signOut.mutate()}
            disabled={signOut.isPending}
            className="rounded-md border border-gray-300 px-3 py-1.5 text-sm transition hover:bg-gray-50 disabled:opacity-50"
          >
            {signOut.isPending ? 'Signing out…' : 'Sign out'}
          </button>
        </div>
      </header>

      {signOut.isError && (
        <p role="alert" className="rounded-md bg-red-50 px-3 py-2 text-sm text-red-800">
          Could not sign you out. Check your connection and try again.
        </p>
      )}
    </>
  )
}
