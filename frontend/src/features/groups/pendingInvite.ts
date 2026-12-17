const KEY = 'splitter.pending-invite'

/**
 * Remembers which invite someone was opening when they were sent off to sign in.
 *
 * Sign-in leaves the app entirely — the browser goes to Google and comes back to the
 * landing page — so a token held in React state would not survive the trip. sessionStorage
 * does, and it is the right lifetime: one tab, until it closes.
 */
export function rememberPendingInvite(token: string): void {
  try {
    sessionStorage.setItem(KEY, token)
  } catch {
    // Private browsing, or storage that is full. The visitor simply reopens the link.
  }
}

/** Reads the pending invite and forgets it, so a resumed join happens exactly once. */
export function takePendingInvite(): string | null {
  try {
    const token = sessionStorage.getItem(KEY)
    sessionStorage.removeItem(KEY)
    return token
  } catch {
    return null
  }
}
