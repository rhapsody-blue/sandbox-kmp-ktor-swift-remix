import { createCookie } from 'remix/cookie'
import { createHttpTaskApi, createInMemoryTaskApi, type JsTaskApi } from '#shared'

import { createAppRouter } from './router.tsx'

const ORIGIN = 'http://localhost:3010'

/** An API whose every call fails like an unreachable server (`"transport"`). */
export function unreachableTaskApi(): JsTaskApi {
  // Nothing listens on port 1, and `fetch` refuses it as a bad port anyway: fails at once.
  return createHttpTaskApi('http://127.0.0.1:1/api')
}

/**
 * The app on an in-memory `TaskApi`, with a cookie jar: the first form post loads `/tasks/new` to get
 * the session cookie and its CSRF token, as a browser would.
 */
export function createTestApp(taskApi: JsTaskApi = createInMemoryTaskApi(false)) {
  const router = createAppRouter({
    taskApi,
    sessionCookie: createCookie('__session', { secrets: ['test-secret'] }),
  })
  let cookie: string | undefined
  let csrfToken: string | undefined

  async function request(path: string, init: RequestInit = {}) {
    const headers = new Headers(init.headers)
    if (cookie) headers.set('Cookie', cookie)
    const response = await router.fetch(new Request(new URL(path, ORIGIN), { ...init, headers, redirect: 'manual' }))
    const setCookie = response.headers.getSetCookie().find((value) => value.startsWith('__session='))
    if (setCookie) cookie = setCookie.split(';', 1)[0]
    return {
      response,
      status: response.status,
      location: response.headers.get('Location'),
      html: await response.text(),
    }
  }

  async function token(): Promise<string> {
    if (!csrfToken) {
      const { html } = await request('/tasks/new')
      csrfToken = html.match(/name="_csrf" value="([^"]+)"/)?.[1]
      if (!csrfToken) throw new Error('No CSRF token on /tasks/new')
    }
    return csrfToken
  }

  return {
    taskApi,
    request,
    token,
    get: (path: string) => request(path),
    /** A form post with the CSRF token; `_method` overrides the method like the pages' forms. */
    async post(path: string, fields: Record<string, string>, headers?: HeadersInit) {
      const body = new URLSearchParams({ _csrf: await token(), ...fields })
      return request(path, { method: 'POST', body, headers })
    },
  }
}
