import { QueryClientProvider } from '@tanstack/react-query'
import { render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter, Route, Routes } from 'react-router'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { createQueryClient } from '@/app/queryClient'
import { GroupActivityPage } from '@/pages/GroupActivityPage'
import { GroupPage } from '@/pages/GroupPage'
import { nothingYet, stubApi, type Handler } from '@/test/api'

const ASHA = { id: 1, name: 'Asha', email: 'asha@example.test', avatarUrl: null }
const RAVI = { id: 2, name: 'Ravi', email: 'ravi@example.test', avatarUrl: null }
const GOA = { id: 7, name: 'Goa Trip', createdBy: 1, members: [ASHA, RAVI] }

const DINNER = {
  id: 42,
  groupId: 7,
  description: 'Dinner',
  amount: '100.00',
  paidBy: 1,
  splitType: 'PERCENTAGE',
  shares: [
    { userId: 1, value: '40.00', amount: '40.00' },
    { userId: 2, value: '60.00', amount: '60.00' },
  ],
  createdBy: 1,
  createdAt: '2026-03-01T10:00:00Z',
  updatedAt: '2026-03-01T10:00:00Z',
  version: 3,
}

const basics: Handler = (url) => {
  if (url.endsWith('/api/me')) return Response.json(ASHA)
  if (url.endsWith('/api/groups/7')) return Response.json(GOA)
  return undefined
}
const page = (...items: unknown[]) => Response.json({ items, nextCursor: null })
const conflict = () => Response.json({ title: 'Conflict', status: 409, detail: 'stale' }, { status: 409 })

function open(path = '/groups/7') {
  const client = createQueryClient()
  client.setDefaultOptions({ queries: { retry: false } })
  return render(
    <QueryClientProvider client={client}>
      <MemoryRouter initialEntries={[path]}>
        <Routes>
          <Route path="/groups/:id" element={<GroupPage />} />
          <Route path="/groups/:id/activity" element={<GroupActivityPage />} />
        </Routes>
      </MemoryRouter>
    </QueryClientProvider>,
  )
}

afterEach(() => vi.unstubAllGlobals())

describe('adding an expense', () => {
  /** Remembers what was sent, so a test can check the request the server would get. */
  function recordingPosts() {
    const sent: unknown[] = []
    const handler: Handler = (url, method, body) => {
      if (method !== 'POST' || !url.endsWith('/expenses')) return undefined
      sent.push(JSON.parse(body))
      return Response.json(DINNER, { status: 201 })
    }
    return { sent, handler }
  }

  it('sends an equal split with no values, and closes the form', async () => {
    const { sent, handler } = recordingPosts()
    stubApi(basics, handler, nothingYet)
    open()

    await userEvent.click(await screen.findByRole('button', { name: 'Add an expense' }))
    await userEvent.type(screen.getByLabelText('What was it for?'), 'Taxi')
    await userEvent.type(screen.getByLabelText('Amount (₹)'), '99.5')
    await userEvent.selectOptions(screen.getByLabelText('Paid by'), 'Ravi')
    await userEvent.click(screen.getByRole('button', { name: 'Save' }))

    expect(await screen.findByRole('button', { name: 'Add an expense' })).toBeInTheDocument()
    expect(sent).toEqual([
      {
        description: 'Taxi',
        amount: '99.5',
        paidBy: 2,
        splitType: 'EQUAL',
        participants: [{ userId: 1 }, { userId: 2 }],
      },
    ])
  })

  it('leaves out people who are unticked', async () => {
    const { sent, handler } = recordingPosts()
    stubApi(basics, handler, nothingYet)
    open()

    await userEvent.click(await screen.findByRole('button', { name: 'Add an expense' }))
    await userEvent.type(screen.getByLabelText('What was it for?'), 'Taxi')
    await userEvent.type(screen.getByLabelText('Amount (₹)'), '60')
    await userEvent.click(screen.getByRole('checkbox', { name: 'You' }))
    await userEvent.click(screen.getByRole('button', { name: 'Save' }))

    await screen.findByRole('button', { name: 'Add an expense' })
    expect(sent).toMatchObject([{ participants: [{ userId: 2 }] }])
  })

  it('does not send exact amounts that miss the total, and says by how much', async () => {
    const { sent, handler } = recordingPosts()
    stubApi(basics, handler, nothingYet)
    open()

    await userEvent.click(await screen.findByRole('button', { name: 'Add an expense' }))
    await userEvent.type(screen.getByLabelText('What was it for?'), 'Hotel')
    await userEvent.type(screen.getByLabelText('Amount (₹)'), '100')
    await userEvent.selectOptions(screen.getByLabelText('Split'), 'By exact amounts')
    await userEvent.type(screen.getByLabelText('You: ₹'), '70')
    await userEvent.type(screen.getByLabelText('Ravi: ₹'), '20.10')
    expect(screen.getByText('₹9.90 left to give out')).toBeInTheDocument()

    await userEvent.click(screen.getByRole('button', { name: 'Save' }))

    expect(await screen.findByText('The amounts add up to ₹90.10, not ₹100.00')).toBeInTheDocument()
    expect(sent).toEqual([])
  })

  it('shows what the server objected to and keeps what was typed', async () => {
    stubApi(
      basics,
      (url, method) =>
        method === 'POST' && url.endsWith('/expenses')
          ? Response.json({ detail: 'The server is busy. Please try again.' }, { status: 503 })
          : undefined,
      nothingYet,
    )
    open()

    await userEvent.click(await screen.findByRole('button', { name: 'Add an expense' }))
    await userEvent.type(screen.getByLabelText('What was it for?'), 'Taxi')
    await userEvent.type(screen.getByLabelText('Amount (₹)'), '60')
    await userEvent.click(screen.getByRole('button', { name: 'Save' }))

    expect(await screen.findByText('The server is busy. Please try again.')).toBeInTheDocument()
    expect(screen.getByLabelText('What was it for?')).toHaveValue('Taxi')
  })
})

describe('an existing expense', () => {
  it('opens for editing with what was entered, and sends the version that was read', async () => {
    let sent: unknown
    stubApi(
      basics,
      (_url, method, body) => {
        if (method !== 'PUT') return undefined
        sent = JSON.parse(body)
        return Response.json(DINNER)
      },
      (url) => (url.includes('/expenses') ? page(DINNER) : undefined),
      nothingYet,
    )
    open()

    await userEvent.click(await screen.findByRole('button', { name: 'Edit Dinner' }))
    expect(screen.getByLabelText('You: %')).toHaveValue('40.00')
    await userEvent.clear(screen.getByLabelText('Amount (₹)'))
    await userEvent.type(screen.getByLabelText('Amount (₹)'), '200')
    await userEvent.click(screen.getByRole('button', { name: 'Save' }))

    await screen.findByRole('button', { name: 'Edit Dinner' })
    expect(sent).toMatchObject({
      version: 3,
      amount: '200',
      participants: [
        { userId: 1, value: '40.00' },
        { userId: 2, value: '60.00' },
      ],
    })
  })

  it('never overwrites a change made meanwhile, and offers to start again from it', async () => {
    let theirsSaved = false
    stubApi(
      basics,
      (_url, method) => {
        if (method !== 'PUT') return undefined
        theirsSaved = true
        return conflict()
      },
      (url) =>
        url.includes('/expenses')
          ? page(theirsSaved ? { ...DINNER, amount: '150.00', version: 4 } : DINNER)
          : undefined,
      nothingYet,
    )
    open()

    await userEvent.click(await screen.findByRole('button', { name: 'Edit Dinner' }))
    await userEvent.clear(screen.getByLabelText('Amount (₹)'))
    await userEvent.type(screen.getByLabelText('Amount (₹)'), '300')
    await userEvent.click(screen.getByRole('button', { name: 'Save' }))

    expect(await screen.findByText(/someone else changed this expense/i)).toBeInTheDocument()
    expect(screen.getByLabelText('Amount (₹)')).toHaveValue('300')

    await userEvent.click(screen.getByRole('button', { name: /load their version/i }))
    expect(await screen.findByDisplayValue('150.00')).toBeInTheDocument()
  })

  it('is deleted only after a second click', async () => {
    let deleted = false
    stubApi(
      basics,
      (_url, method) => {
        if (method !== 'DELETE') return undefined
        deleted = true
        return new Response(null, { status: 204 })
      },
      (url) => (url.includes('/expenses') ? (deleted ? page() : page(DINNER)) : undefined),
      nothingYet,
    )
    open()

    await userEvent.click(await screen.findByRole('button', { name: 'Delete Dinner' }))
    expect(deleted).toBe(false)
    await userEvent.click(screen.getByRole('button', { name: 'Yes, delete' }))

    expect(await screen.findByText(/nothing yet/i)).toBeInTheDocument()
  })

  it('cannot be edited once someone in it has left, because saving would drop them', async () => {
    const withLeaver = { ...DINNER, shares: [...DINNER.shares, { userId: 9, value: '0', amount: '0.00' }] }
    stubApi(basics, (url) => (url.includes('/expenses') ? page(withLeaver) : undefined), nothingYet)
    open()

    expect(await screen.findByText(/includes someone who left/i)).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Edit Dinner' })).not.toBeInTheDocument()
  })
})

describe('balances', () => {
  const owing: Handler = (url) =>
    url.endsWith('/balances')
      ? Response.json({
          balances: [
            { userId: 1, net: '60.00', member: true },
            { userId: 2, net: '-60.00', member: true },
          ],
          payments: [{ fromUserId: 2, toUserId: 1, amount: '60.00' }],
        })
      : undefined

  it('says who owes and who is owed, in words', async () => {
    stubApi(basics, owing, nothingYet)
    open()

    const rows = within(await screen.findByRole('list', { name: 'Balances' })).getAllByRole('listitem')
    expect(rows.map((row) => row.textContent)).toEqual(['Youget back ₹60.00', 'Raviowes ₹60.00'])
  })

  it('records a suggested payment and then shows everyone settled', async () => {
    let paid: unknown
    stubApi(
      basics,
      (url, method, body) => {
        if (method !== 'POST' || !url.endsWith('/settlements')) return undefined
        paid = JSON.parse(body)
        return Response.json({ id: 1 }, { status: 201 })
      },
      (url, ...rest) => (paid ? undefined : owing(url, ...rest)),
      nothingYet,
    )
    open()

    await userEvent.click(await screen.findByRole('button', { name: 'Mark as paid: Ravi to you' }))

    expect(await screen.findByText('Everyone is settled up.')).toBeInTheDocument()
    expect(paid).toEqual({ fromUserId: 2, toUserId: 1, amount: '60.00' })
  })
})

describe('the activity feed', () => {
  const entry = (id: number, type: string, actor: object, details: object) => ({
    id,
    type,
    actor,
    details,
    groupId: 7,
    groupName: 'Goa Trip',
    at: '2026-03-01T10:00:00Z',
  })
  const summary = { description: 'Dinner', amount: '300.00', paidBy: ASHA, splitType: 'EQUAL' }

  it('turns each kind of entry into a sentence', async () => {
    stubApi(
      basics,
      (url) =>
        url.includes('/activity')
          ? page(
              entry(5, 'SETTLEMENT_RECORDED', RAVI, { settlementId: 1, from: RAVI, to: ASHA, amount: '60.00' }),
              entry(4, 'EXPENSE_UPDATED', RAVI, {
                expenseId: 42,
                before: summary,
                after: { ...summary, amount: '350.00', paidBy: RAVI },
                sharesChanged: true,
              }),
              entry(3, 'EXPENSE_ADDED', ASHA, { expenseId: 42, expense: summary }),
              entry(2, 'MEMBER_JOINED', RAVI, {}),
              entry(1, 'SOMETHING_NEW', RAVI, {}),
            )
          : undefined,
      nothingYet,
    )
    open('/groups/7/activity')

    const rows = within(await screen.findByRole('list', { name: 'Activity' })).getAllByRole('listitem')
    expect(rows.map((row) => row.querySelector('p')?.textContent)).toEqual([
      'Ravi recorded their payment of ₹60.00 to you',
      'Ravi changed Dinner: ₹300.00 to ₹350.00, now paid by Ravi',
      'You added Dinner (₹300.00)',
      'Ravi joined',
      'Ravi did something this version of the app cannot describe yet',
    ])
  })
})
