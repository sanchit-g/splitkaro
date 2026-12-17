import { QueryClientProvider } from '@tanstack/react-query'
import { render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter, Route, Routes } from 'react-router'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { createQueryClient } from '@/app/queryClient'
import { RequireAuth } from '@/features/auth/RequireAuth'
import { GroupPage } from '@/pages/GroupPage'
import { GroupsPage } from '@/pages/GroupsPage'
import { HomePage } from '@/pages/HomePage'
import { JoinPage } from '@/pages/JoinPage'
import { LoginPage } from '@/pages/LoginPage'

const ASHA = { id: 1, name: 'Asha Sharma', email: 'asha@example.test', avatarUrl: null }
const RAVI = { id: 2, name: 'Ravi Kumar', email: 'ravi@example.test', avatarUrl: null }

const GOA = {
  id: 7,
  name: 'Goa Trip',
  createdBy: ASHA.id,
  members: [
    { ...ASHA, joinedAt: '2026-03-01T10:00:00Z' },
    { ...RAVI, joinedAt: '2026-03-02T10:00:00Z' },
  ],
}

type Handler = (url: string, method: string, body: string) => Response | undefined

/** Answers calls by route, so a test says what the server does rather than what was called. */
function stubApi(...handlers: Handler[]) {
  vi.stubGlobal(
    'fetch',
    vi.fn(async (input: Request | string, init?: RequestInit) => {
      const url = typeof input === 'string' ? input : input.url
      const method = (typeof input === 'string' ? init?.method : input.method) ?? 'GET'
      const body = typeof input === 'string' ? '' : await input.clone().text()
      for (const handler of handlers) {
        const response = handler(url, method, body)
        if (response) return response
      }
      return new Response(null, { status: 404 })
    }),
  )
}

const signedIn: Handler = (url) => (url.includes('/api/me') ? Response.json(ASHA) : undefined)
const signedOut: Handler = (url) =>
  url.includes('/api/me') ? new Response(null, { status: 401 }) : undefined

function renderAt(path: string) {
  const client = createQueryClient()
  client.setDefaultOptions({ queries: { retry: false } })

  return render(
    <QueryClientProvider client={client}>
      <MemoryRouter initialEntries={[path]}>
        <Routes>
          <Route path="/login" element={<LoginPage />} />
          <Route path="/join/:token" element={<JoinPage />} />
          <Route path="/" element={<RequireAuth><HomePage /></RequireAuth>} />
          <Route path="/groups" element={<RequireAuth><GroupsPage /></RequireAuth>} />
          <Route path="/groups/:id" element={<RequireAuth><GroupPage /></RequireAuth>} />
        </Routes>
      </MemoryRouter>
    </QueryClientProvider>,
  )
}

afterEach(() => {
  vi.unstubAllGlobals()
  sessionStorage.clear()
})

describe('the groups list', () => {
  it('shows each group with how many people are in it', async () => {
    stubApi(signedIn, (url) =>
      url.endsWith('/api/groups')
        ? Response.json([
            { id: 7, name: 'Goa Trip', createdBy: 1, memberCount: 2 },
            { id: 8, name: 'Flat 4B', createdBy: 1, memberCount: 1 },
          ])
        : undefined,
    )

    renderAt('/groups')

    expect(await screen.findByText('Goa Trip')).toBeInTheDocument()
    expect(screen.getByText('2 members')).toBeInTheDocument()
    expect(screen.getByText('1 member')).toBeInTheDocument()
  })

  it('invites the first group when there are none', async () => {
    stubApi(signedIn, (url) => (url.endsWith('/api/groups') ? Response.json([]) : undefined))

    renderAt('/groups')

    expect(await screen.findByText(/no groups yet/i)).toBeInTheDocument()
  })

  it('creates a group and clears the field', async () => {
    let created = false
    stubApi(signedIn, (url, method) => {
      if (!url.endsWith('/api/groups')) return undefined
      if (method === 'POST') {
        created = true
        return Response.json({ id: 9, name: 'Goa Trip', createdBy: 1, members: [] })
      }
      return Response.json(created ? [{ id: 9, name: 'Goa Trip', createdBy: 1, memberCount: 1 }] : [])
    })

    renderAt('/groups')
    await screen.findByText(/no groups yet/i)

    await userEvent.type(screen.getByLabelText(/new group name/i), 'Goa Trip')
    await userEvent.click(screen.getByRole('button', { name: /^create$/i }))

    expect(await screen.findByText('Goa Trip')).toBeInTheDocument()
    expect(screen.getByLabelText(/new group name/i)).toHaveValue('')
  })

  it('says what went wrong when creating fails', async () => {
    stubApi(signedIn, (url, method) => {
      if (!url.endsWith('/api/groups')) return undefined
      if (method === 'POST') {
        return Response.json({ detail: 'That request could not be accepted.' }, { status: 400 })
      }
      return Response.json([])
    })

    renderAt('/groups')
    await screen.findByText(/no groups yet/i)

    await userEvent.type(screen.getByLabelText(/new group name/i), 'x')
    await userEvent.click(screen.getByRole('button', { name: /^create$/i }))

    expect(await screen.findByRole('alert')).toHaveTextContent(/could not be accepted/i)
  })
})

describe('one group', () => {
  it('lists the members and marks the creator', async () => {
    stubApi(signedIn, (url) => (url.includes('/api/groups/7') ? Response.json(GOA) : undefined))

    renderAt('/groups/7')

    const members = within(await screen.findByRole('list', { name: /members/i }))
    const asha = members.getByText('Asha Sharma').closest('li') as HTMLElement
    expect(within(asha).getByText('creator')).toBeInTheDocument()
    expect(members.getByText('Ravi Kumar')).toBeInTheDocument()
  })

  it('reports a group that is not yours as not found', async () => {
    stubApi(signedIn, (url) =>
      url.includes('/api/groups/7')
        ? Response.json({ detail: 'No group group#7 is visible to this user' }, { status: 404 })
        : undefined,
    )

    renderAt('/groups/7')

    expect(await screen.findByText(/group not found/i)).toBeInTheDocument()
  })

  it('shows an invite link only after one is created', async () => {
    stubApi(signedIn, (url, method) => {
      if (url.includes('/api/groups/7/invite') && method === 'POST') {
        return Response.json({ token: 'abc123' })
      }
      return url.includes('/api/groups/7') ? Response.json(GOA) : undefined
    })

    renderAt('/groups/7')
    await screen.findByText('Goa Trip')

    expect(screen.queryByText(/\/join\/abc123/)).not.toBeInTheDocument()

    await userEvent.click(screen.getByRole('button', { name: /create invite link/i }))

    expect(await screen.findByText(/\/join\/abc123/)).toBeInTheDocument()
  })

  it('offers no Leave to the creator, who cannot leave', async () => {
    stubApi(signedIn, (url) => (url.includes('/api/groups/7') ? Response.json(GOA) : undefined))

    renderAt('/groups/7')
    await screen.findByText('Goa Trip')

    expect(screen.queryByRole('button', { name: /leave this group/i })).not.toBeInTheDocument()
  })

  it('offers Leave to a member who did not create it', async () => {
    stubApi(
      (url) => (url.includes('/api/me') ? Response.json(RAVI) : undefined),
      (url) => (url.includes('/api/groups/7') ? Response.json(GOA) : undefined),
    )

    renderAt('/groups/7')
    await screen.findByText('Goa Trip')

    expect(await screen.findByRole('button', { name: /leave this group/i })).toBeInTheDocument()
  })
})

describe('an invite link', () => {
  const preview = { groupName: 'Goa Trip', memberCount: 2 }

  it('shows a signed-out visitor what they were invited to', async () => {
    stubApi(signedOut, (url) =>
      url.includes('/api/public/invites/abc123') ? Response.json(preview) : undefined,
    )

    renderAt('/join/abc123')

    expect(await screen.findByText('Goa Trip')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: /sign in with google to join/i })).toBeInTheDocument()
  })

  it('remembers the invite across sign-in, which leaves the app', async () => {
    stubApi(signedOut, (url) =>
      url.includes('/api/public/invites/abc123') ? Response.json(preview) : undefined,
    )
    const assign = vi.fn()
    vi.stubGlobal('location', { ...window.location, assign, origin: 'http://localhost' })

    renderAt('/join/abc123')
    await userEvent.click(await screen.findByRole('button', { name: /sign in with google/i }))

    expect(sessionStorage.getItem('splitter.pending-invite')).toBe('abc123')
    expect(assign).toHaveBeenCalledWith('/oauth2/authorization/google')
  })

  it('takes a signed-in visitor into the group when they accept', async () => {
    stubApi(signedIn, (url, method) => {
      if (url.includes('/api/public/invites/abc123')) return Response.json(preview)
      if (url.includes('/api/invites/abc123/accept') && method === 'POST') return Response.json(GOA)
      if (url.includes('/api/groups/7')) return Response.json(GOA)
      return undefined
    })

    renderAt('/join/abc123')
    await userEvent.click(await screen.findByRole('button', { name: /join goa trip/i }))

    expect(await screen.findByText('Ravi Kumar')).toBeInTheDocument()
  })

  it('says a dead link is dead rather than failing silently', async () => {
    stubApi(signedOut, (url) =>
      url.includes('/api/public/invites/abc123')
        ? Response.json({ detail: 'That invite link has expired' }, { status: 410 })
        : undefined,
    )

    renderAt('/join/abc123')

    expect(await screen.findByRole('alert')).toHaveTextContent(/has expired/i)
  })

  it('resumes the invite after signing in', async () => {
    sessionStorage.setItem('splitter.pending-invite', 'abc123')
    stubApi(signedIn, (url) =>
      url.includes('/api/public/invites/abc123') ? Response.json(preview) : undefined,
    )

    renderAt('/')

    expect(await screen.findByRole('button', { name: /join goa trip/i })).toBeInTheDocument()
    expect(sessionStorage.getItem('splitter.pending-invite')).toBeNull()
  })
})
