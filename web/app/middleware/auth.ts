import { getContext } from 'remix/middleware/async-context'
import { getCsrfToken } from 'remix/middleware/csrf'
import { redirect } from 'remix/response/redirect'
import { createContextKey, type Middleware } from 'remix/router'
import { Session } from 'remix/session'
import type { JsConnection, JsTaskApi } from '#shared'

import { isApiError } from '../data/api-errors.ts'
import type { Backend } from '../data/backend.ts'
import { routes } from '../routes.ts'

/** The session key that holds the API tokens and the user (`shared`'s session JSON). */
export const AUTH_SESSION_KEY = 'auth'

/** The flash key for the login page's notice ("Your session has expired. ..."). */
export const NOTICE_FLASH_KEY = 'notice'

export const BackendKey = createContextKey<Backend>()
export const ConnectionKey = createContextKey<JsConnection>()
export const TaskApiKey = createContextKey<JsTaskApi>()

/**
 * Signs requests in with the tokens in the session. Every page but the login page and the assets
 * needs a session: without one, the request is sent to `/login`. Actions get `context.backend` (for
 * the login page) and `context.taskApi` (the signed-in user's tasks). After the request, refreshed
 * tokens are written back to the session; when the API ended the session (`"unauthorized"`), the
 * browser goes back to `/login` with the "session expired" notice.
 *
 * Install after the session middleware and `renderErrors()`, so it sees errors before they become
 * the "unexpected error" page.
 */
export function authentication(backend: Backend) {
  return [provideBackend(backend), authenticate()] as const
}

function provideBackend(backend: Backend): Middleware<{ key: typeof BackendKey; value: Backend; property: 'backend' }> {
  return (context, next) => {
    context.set(BackendKey, backend, { property: 'backend' })
    return next()
  }
}

function authenticate(): Middleware<{ key: typeof TaskApiKey; value: JsTaskApi; property: 'taskApi' }> {
  return async (context, next) => {
    const { pathname } = context.url
    if (pathname.startsWith('/assets/')) return next()

    const cookieSession = context.get(Session)
    const backend = context.get(BackendKey)
    if (!cookieSession || !backend) throw new Error('authenticate() needs session() and provideBackend() first')
    const stored = cookieSession.get(AUTH_SESSION_KEY)
    const session = typeof stored === 'string' ? stored : null
    const connection = backend.connect(session)
    if (pathname === routes.login.index.href()) {
      return connection ? redirect(routes.home.href(), 303) : next()
    }
    if (!connection) return redirect(routes.login.index.href(), 303)

    context.set(ConnectionKey, connection)
    context.set(TaskApiKey, connection.tasks, { property: 'taskApi' })
    try {
      return await next()
    } catch (error) {
      if (!isApiError(error, 'unauthorized')) throw error
      cookieSession.flash(NOTICE_FLASH_KEY, error.userMessage)
      return redirect(routes.login.index.href(), 303)
    } finally {
      // Logging out destroys the session; otherwise keep it in step with the tokens.
      const updated = connection.session()
      if (!cookieSession.destroyed && updated !== session) {
        if (updated == null) cookieSession.unset(AUTH_SESSION_KEY)
        else cookieSession.set(AUTH_SESSION_KEY, updated)
      }
    }
  }
}

/** The sidebar's account section: who is signed in, and the token for the logout form. */
export interface Account {
  signInName: string
  isAdmin: boolean
  csrfToken: string
}

/** The signed-in account of the current request, or `null` (signed out, or outside a request). */
export function currentAccount(): Account | null {
  let context: ReturnType<typeof getContext>
  try {
    context = getContext()
  } catch {
    return null // rendered outside a request (component tests)
  }
  const user = context.has(ConnectionKey) ? context.get(ConnectionKey)?.user : null
  if (!user) return null
  return { signInName: user.signInName, isAdmin: user.isAdmin, csrfToken: getCsrfToken(context) }
}
