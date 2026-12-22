import { QueryClientProvider } from '@tanstack/react-query'
import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter, Route, Routes } from 'react-router'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { createQueryClient } from '@/app/queryClient'
import { RequireAuth } from '@/features/auth/RequireAuth'
import { HomePage } from '@/pages/HomePage'
import { LoginPage } from '@/pages/LoginPage'

const ASHA = {
  id: 1,
  name: 'Asha Sharma',
  email: 'asha@example.test',
  avatarUrl: 'https://example.test/asha.png',
}

const noActivity = () => Response.json({ items: [], nextCursor: null })

function respondToMe(status: number, body?: unknown) {
  vi.stubGlobal(
    'fetch',
    vi.fn(async (request: Request) => {
      if (status !== 200) return new Response(null, { status })
      return request.url.includes('/api/activity') ? noActivity() : Response.json(body)
    }),
  )
}

function renderApp(initialPath: string) {
  const client = createQueryClient()
  client.setDefaultOptions({ queries: { retry: false } })

  return render(
    <QueryClientProvider client={client}>
      <MemoryRouter initialEntries={[initialPath]}>
        <Routes>
          <Route path="/login" element={<LoginPage />} />
          <Route
            path="/"
            element={
              <RequireAuth>
                <HomePage />
              </RequireAuth>
            }
          />
        </Routes>
      </MemoryRouter>
    </QueryClientProvider>,
  )
}

describe('signed-out visitor', () => {
  afterEach(() => vi.unstubAllGlobals())

  it('is sent to the login page', async () => {
    respondToMe(401)
    renderApp('/')

    expect(await screen.findByRole('button', { name: /continue with google/i })).toBeInTheDocument()
  })

  it('is handed to the backend when they choose Google', async () => {
    respondToMe(401)
    const assign = vi.fn()
    vi.stubGlobal('location', { ...window.location, assign })
    renderApp('/login')

    await userEvent.click(await screen.findByRole('button', { name: /continue with google/i }))

    expect(assign).toHaveBeenCalledWith('/oauth2/authorization/google')
  })
})

describe('signed-in user', () => {
  afterEach(() => vi.unstubAllGlobals())

  it('sees the app rather than the login page', async () => {
    respondToMe(200, ASHA)
    renderApp('/')

    expect(await screen.findByText('Asha Sharma')).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: /continue with google/i })).not.toBeInTheDocument()
  })

  it('is kept off the login page', async () => {
    respondToMe(200, ASHA)
    renderApp('/login')

    expect(await screen.findByText('Asha Sharma')).toBeInTheDocument()
  })
})

describe('unreachable backend', () => {
  afterEach(() => vi.unstubAllGlobals())

  it('says so instead of pretending the user is signed out', async () => {
    respondToMe(503)
    renderApp('/')

    expect(await screen.findByRole('alert')).toHaveTextContent(/cannot reach the server/i)
  })
})

describe('signing out', () => {
  afterEach(() => vi.unstubAllGlobals())

  it('returns to the login page', async () => {
    let signedIn = true
    vi.stubGlobal(
      'fetch',
      vi.fn(async (input: Request | string) => {
        const url = typeof input === 'string' ? input : input.url
        if (url.includes('/api/logout')) {
          signedIn = false
          return new Response(null, { status: 204 })
        }
        if (url.includes('/api/activity')) return noActivity()
        return signedIn ? Response.json(ASHA) : new Response(null, { status: 401 })
      }),
    )

    renderApp('/')
    await screen.findByText('Asha Sharma')

    await userEvent.click(screen.getByRole('button', { name: /sign out/i }))

    expect(await screen.findByRole('button', { name: /continue with google/i })).toBeInTheDocument()
  })
})

describe('sign-out that fails', () => {
  afterEach(() => vi.unstubAllGlobals())

  it('says so and leaves the user signed in', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn(async (input: Request | string) => {
        const url = typeof input === 'string' ? input : input.url
        if (url.includes('/api/logout')) return new Response(null, { status: 503 })
        if (url.includes('/api/activity')) return noActivity()
        return Response.json(ASHA)
      }),
    )

    renderApp('/')
    await screen.findByText('Asha Sharma')

    await userEvent.click(screen.getByRole('button', { name: /sign out/i }))

    expect(await screen.findByRole('alert')).toHaveTextContent(/could not sign you out/i)
    expect(screen.getByText('Asha Sharma')).toBeInTheDocument()
  })
})
