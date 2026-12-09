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

function respondToMe(status: number, body?: unknown) {
  vi.stubGlobal(
    'fetch',
    vi.fn(async () =>
      status === 200 ? Response.json(body) : new Response(null, { status }),
    ),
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
