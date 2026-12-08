import { type Cookie, createCookie } from 'remix/cookie'
import { cop } from 'remix/middleware/cop'
import { csrf } from 'remix/middleware/csrf'
import { session } from 'remix/middleware/session'
import { createCookieSessionStorage } from 'remix/session-storage/cookie'

const DEVELOPMENT_SECRET = 'development-only-session-secret'

/**
 * The signed session cookie that holds the CSRF token and, once signed in, the API tokens (HttpOnly,
 * so page scripts never see them). `SESSION_SECRET` is required in production.
 */
export function createSessionCookie(): Cookie {
  let secret = process.env.SESSION_SECRET
  if (!secret) {
    if (process.env.NODE_ENV === 'production') throw new Error('SESSION_SECRET is not set')
    secret = DEVELOPMENT_SECRET
  }
  return createCookie('__session', { secrets: [secret], sameSite: 'lax', httpOnly: true })
}

/**
 * Cross-site request protection for the forms: `cop()` rejects cross-origin browser posts early
 * (`Sec-Fetch-Site` / `Origin`), then `csrf()` checks the session's synchronizer token in the `_csrf`
 * field. Install after `formData()`. Pages read the token with `getCsrfToken(context)`.
 */
export function csrfProtection(cookie: Cookie) {
  return [cop(), session(cookie, createCookieSessionStorage()), csrf()] as const
}
