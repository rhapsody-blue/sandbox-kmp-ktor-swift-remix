import { createCookie } from 'remix/cookie'
import { createCookieSessionStorage } from 'remix/session-storage/cookie'
import { createHttpBackend, createInMemoryBackend } from '#shared'

import type { Backend } from './data/backend.ts'
import { createAppRouter } from './router.tsx'

const ORIGIN = 'http://localhost:3010'

/** Signs in like the in-memory backend, but every task call fails like an unreachable server (`"transport"`). */
export function unreachableBackend(): Backend {
  const accounts = createInMemoryBackend(false)
  // Nothing listens on port 1, and `fetch` refuses it as a bad port anyway: fails at once.
  const unreachable = createHttpBackend('http://127.0.0.1:1/api')
  return {
    signIn: (email, password) => accounts.signIn(email, password),
    signOut: (session) => accounts.signOut(session),
    connect: (session) => unreachable.connect(session),
  }
}

export interface TestAppOptions {
  backend?: Backend
  /** Who the cookie jar signs in as before its first request (through `/login`); `null` stays signed out. */
  signInAs?: string | null
}

/**
 * The app on an in-memory backend (alice@example.com and bob@example.com, password `password`), with
 * a cookie jar that signs in through the login form first, as a browser would. `tasks()` is the
 * signed-in user's task API, for arranging and checking data.
 */
export function createTestApp({
  backend = createInMemoryBackend(false),
  signInAs = 'alice@example.com',
}: TestAppOptions = {}) {
  const sessionCookie = createCookie('__session', { secrets: ['test-secret'] })
  const router = createAppRouter({ backend, sessionCookie })
  let cookie: string | undefined
  let csrfToken: string | undefined
  let started = signInAs === null

  async function send(path: string, init: RequestInit = {}) {
    const headers = new Headers(init.headers)
    if (cookie) headers.set('Cookie', cookie)
    const response = await router.fetch(new Request(new URL(path, ORIGIN), { ...init, headers, redirect: 'manual' }))
    const setCookie = response.headers.getSetCookie().find((value) => value.startsWith('__session='))
    if (setCookie) cookie = setCookie.split(';', 1)[0]
    const html = await response.text()
    const token = html.match(/name="_csrf" value="([^"]+)"/)?.[1]
    if (token) csrfToken = token
    return { response, status: response.status, location: response.headers.get('Location'), html }
  }

  async function request(path: string, init: RequestInit = {}) {
    if (!started) {
      started = true
      await signIn(signInAs as string)
    }
    return send(path, init)
  }

  /** Loads `/login` for a CSRF token if there is none yet. */
  async function token(): Promise<string> {
    if (!csrfToken) await send('/login')
    if (!csrfToken) throw new Error('No CSRF token on /login')
    return csrfToken
  }

  async function post(path: string, fields: Record<string, string>, headers?: HeadersInit) {
    const body = new URLSearchParams({ _csrf: await token(), ...fields })
    return request(path, { method: 'POST', body, headers })
  }

  async function signIn(email: string, password = 'password') {
    started = true
    const body = new URLSearchParams({ _csrf: await token(), email, password })
    const result = await send('/login', { method: 'POST', body })
    if (result.status !== 303) throw new Error(`Signing in as ${email} failed with ${result.status}`)
    return result
  }

  /** The API session (`shared`'s session JSON) in the cookie jar's session, if signed in. */
  async function authSession(): Promise<string | null> {
    const session = await createCookieSessionStorage().read(await sessionCookie.parse(cookie ?? null))
    const value = session.get('auth')
    return typeof value === 'string' ? value : null
  }

  return {
    backend,
    /** The cookie jar's `__session` cookie (`name=value`); set it to replay an older one. */
    get cookie() {
      return cookie
    },
    set cookie(value: string | undefined) {
      cookie = value
    },
    request,
    token,
    signIn,
    authSession,
    get: (path: string) => request(path),
    post,
    /** The signed-in user's tasks, through a connection of its own (signs the cookie jar in first). */
    async tasks() {
      if (!started) {
        started = true
        await signIn(signInAs as string)
      }
      const session = await authSession()
      const connection = session ? backend.connect(session) : null
      if (!connection) throw new Error('Not signed in')
      return connection.tasks
    },
  }
}
