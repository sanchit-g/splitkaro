import { useCurrentUser, useSignOut } from '@/features/auth/useCurrentUser'

export function HomePage() {
  const { data: user } = useCurrentUser()
  const signOut = useSignOut()

  return (
    <main className="mx-auto flex min-h-screen max-w-2xl flex-col gap-8 p-6">
      <header className="flex items-center justify-between gap-4 border-b border-gray-200 pb-4">
        <h1 className="text-2xl font-semibold tracking-tight">Splitter</h1>

        <div className="flex items-center gap-3">
          {user?.avatarUrl && (
            <img src={user.avatarUrl} alt="" className="size-8 rounded-full" referrerPolicy="no-referrer" />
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

      <section className="space-y-2">
        <h2 className="text-lg font-medium">You are signed in</h2>
        <p className="text-gray-600">
          Groups and expenses come next. For now this page just proves the session works.
        </p>
      </section>
    </main>
  )
}
