import createClient, { type Middleware } from 'openapi-fetch'
import type { paths } from './schema'

const UNSAFE_METHODS = new Set(['POST', 'PUT', 'PATCH', 'DELETE'])

function readCookie(name: string): string | undefined {
  return document.cookie
    .split('; ')
    .find((c) => c.startsWith(`${name}=`))
    ?.split('=')[1]
}

/** Echo Spring Security's XSRF-TOKEN cookie back as a header on state-changing requests. */
const csrfMiddleware: Middleware = {
  onRequest({ request }) {
    if (UNSAFE_METHODS.has(request.method)) {
      const token = readCookie('XSRF-TOKEN')
      if (token) request.headers.set('X-XSRF-TOKEN', decodeURIComponent(token))
    }
    return request
  },
}

/**
 * Typed API client. Types in ./schema.d.ts are generated from the backend's
 * OpenAPI spec (`npm run generate:api`), so a changed DTO breaks the build here.
 */
// Same origin as the page: the Vite dev proxy / production reverse proxy forwards to Spring.
export const api = createClient<paths>({
  baseUrl: window.location.origin,
  credentials: 'include',
  // Resolve fetch at call time (not import time) so tests can stub it.
  fetch: (request) => globalThis.fetch(request),
})
api.use(csrfMiddleware)
