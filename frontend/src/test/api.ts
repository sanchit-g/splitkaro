import { vi } from 'vitest'

export type Handler = (url: string, method: string, body: string) => Response | undefined

/** A group nobody has spent anything in yet. Tests about money answer these themselves. */
const nothingYet: Handler = (url, method) => {
  if (method !== 'GET') return undefined
  const path = new URL(url, 'http://localhost').pathname
  if (/\/(expenses|settlements|activity)$/.test(path)) return Response.json({ items: [], nextCursor: null })
  if (path.endsWith('/balances')) return Response.json({ balances: [], payments: [] })
  return undefined
}

/** Answers calls by route, so a test says what the server does rather than what was called. */
export function stubApi(...handlers: Handler[]) {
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

export { nothingYet }
