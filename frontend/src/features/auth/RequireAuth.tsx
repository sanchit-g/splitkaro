import type { ReactNode } from 'react'
import { Navigate, useLocation } from 'react-router'
import { useCurrentUser } from './useCurrentUser'

/** Keeps a page behind sign-in, sending signed-out visitors to the login page. */
export function RequireAuth({ children }: { children: ReactNode }) {
  const { data: user, isPending, isError } = useCurrentUser()
  const location = useLocation()

  if (isPending) {
    return (
      <output className="flex min-h-screen items-center justify-center text-gray-500">
        Loading…
      </output>
    )
  }

  if (isError) {
    return (
      <div role="alert" className="flex min-h-screen flex-col items-center justify-center gap-2 p-6">
        <p className="text-lg font-medium">Cannot reach the server</p>
        <p className="text-sm text-gray-600">Check that the backend is running, then reload.</p>
      </div>
    )
  }

  if (!user) {
    return <Navigate to="/login" replace state={{ from: location.pathname }} />
  }

  return children
}
