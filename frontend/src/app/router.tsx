import { createBrowserRouter } from 'react-router'
import { RequireAuth } from '@/features/auth/RequireAuth'
import { GroupActivityPage } from '@/pages/GroupActivityPage'
import { GroupPage } from '@/pages/GroupPage'
import { GroupsPage } from '@/pages/GroupsPage'
import { HomePage } from '@/pages/HomePage'
import { JoinPage } from '@/pages/JoinPage'
import { LoginPage } from '@/pages/LoginPage'

/** Only /login and /join are reachable signed out; /join needs to be, or an invite is a dead end. */
export const router = createBrowserRouter([
  { path: '/login', element: <LoginPage /> },
  { path: '/join/:token', element: <JoinPage /> },
  {
    path: '/',
    element: (
      <RequireAuth>
        <HomePage />
      </RequireAuth>
    ),
  },
  {
    path: '/groups',
    element: (
      <RequireAuth>
        <GroupsPage />
      </RequireAuth>
    ),
  },
  {
    path: '/groups/:id',
    element: (
      <RequireAuth>
        <GroupPage />
      </RequireAuth>
    ),
  },
  {
    path: '/groups/:id/activity',
    element: (
      <RequireAuth>
        <GroupActivityPage />
      </RequireAuth>
    ),
  },
])
