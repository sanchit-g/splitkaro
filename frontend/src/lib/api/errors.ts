/** An API call that came back with a problem response. Carries the status so pages can react. */
export class ApiError extends Error {
  readonly status: number

  constructor(status: number, message: string) {
    super(message)
    this.name = 'ApiError'
    this.status = status
  }
}

type ProblemDetail = { detail?: string; title?: string }

/**
 * Checks a call that returns nothing. A 204 has no body, so there is no data to unwrap and
 * only the status matters.
 */
export function expectOk(
  result: { error?: unknown; response: Response },
  fallback: string,
): void {
  if (!result.response.ok) {
    const problem = result.error as ProblemDetail | undefined
    throw new ApiError(result.response.status, problem?.detail ?? fallback)
  }
}

/**
 * Turns an openapi-fetch result into the data, or throws.
 *
 * The backend answers failures with RFC 7807, so `detail` is a sentence written for a person
 * — "That invite link has expired". Fall back to the generic message when there isn't one,
 * never to the raw body.
 */
export function unwrap<T>(
  result: { data?: T; error?: unknown; response: Response },
  fallback: string,
): T {
  if (!result.response.ok) {
    const problem = result.error as ProblemDetail | undefined
    throw new ApiError(result.response.status, problem?.detail ?? fallback)
  }
  if (result.data === undefined) {
    throw new ApiError(result.response.status, fallback)
  }
  return result.data
}
