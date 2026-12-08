import * as assert from 'remix/assert'
import { describe, it } from 'remix/test'
import { createInMemoryBackend } from '#shared'

import { routes } from '../../routes.ts'
import { createTestApp } from '../../testing.ts'

describe('signing in', () => {
  it('sends signed-out visitors to the login page', async () => {
    const app = createTestApp({ signInAs: null })
    for (const path of ['/', '/tasks/new', '/nope']) {
      const { status, location } = await app.get(path)
      assert.equal(status, 303, path)
      assert.equal(location, '/login', path)
    }
  })

  it('shows the login form without the sidebar', async () => {
    const app = createTestApp({ signInAs: null })
    const { status, html } = await app.get(routes.login.index.href())

    assert.equal(status, 200)
    assert.match(html, /<title>Log in \| Task Manager<\/title>/)
    assert.match(html, /Welcome to Task Manager/)
    assert.match(html, /Sign in to create and manage your tasks\./)
    assert.match(html, /<form method="post" action="\/login"/)
    assert.match(html, /name="_csrf" value="[^"]+"/)
    assert.match(html, /autocomplete="username"/)
    assert.match(html, /autocomplete="current-password"/)
    assert.doesNotMatch(html, /<aside/)
  })

  it('signs in and shows who is signed in, with Log out', async () => {
    const app = createTestApp({ signInAs: null })
    const { status, location } = await app.post(routes.login.action.href(), {
      email: ' Alice@Example.com',
      password: 'password',
    })
    assert.equal(status, 303)
    assert.equal(location, '/')

    const { html } = await app.get('/')
    assert.match(html, /Signed in as <span class="font-medium">alice@example\.com<\/span>/)
    assert.doesNotMatch(html, /\(admin\)/)
    assert.match(html, /<form method="post" action="\/logout">/)
  })

  it('shows the API message for a wrong password and keeps the email (422)', async () => {
    const app = createTestApp({ signInAs: null })
    const { status, html } = await app.post(routes.login.action.href(), {
      email: 'alice@example.com',
      password: 'nope',
    })
    assert.equal(status, 422)
    assert.match(html, /role="alert"/)
    assert.match(html, /Try another email address or password\./)
    assert.match(html, /value="alice@example\.com"/)
    assert.equal(await app.authSession(), null)
  })

  it('shows field errors for blank fields (422)', async () => {
    const app = createTestApp({ signInAs: null })
    const { status, html } = await app.post(routes.login.action.href(), { email: '', password: '' })
    assert.equal(status, 422)
    assert.match(html, /<p id="email_error"[^>]*>Email address is required<\/p>/)
    assert.match(html, /<p id="password_error"[^>]*>Password is required<\/p>/)
    assert.match(html, /id="email"[^>]*aria-invalid="true"/)
  })

  it('rejects a login post without the CSRF token', async () => {
    const app = createTestApp({ signInAs: null })
    await app.token()
    const { status } = await app.request(routes.login.action.href(), {
      method: 'POST',
      body: new URLSearchParams({ email: 'alice@example.com', password: 'password' }),
    })
    assert.equal(status, 403)
    assert.equal(await app.authSession(), null)
  })

  it('sends a signed-in user from the login page to the tasks', async () => {
    const app = createTestApp()
    const { status, location } = await app.get(routes.login.index.href())
    assert.equal(status, 303)
    assert.equal(location, '/')
  })
})

describe('logging out', () => {
  it('drops the session and returns to the login page', async () => {
    const app = createTestApp()
    await app.get('/')
    const { status, location } = await app.post(routes.logout.href(), {})
    assert.equal(status, 303)
    assert.equal(location, '/login')
    assert.equal(await app.authSession(), null)

    const after = await app.get('/')
    assert.equal(after.status, 303)
    assert.equal(after.location, '/login')
  })
})

describe('sessions', () => {
  it('return to the login page with a notice once the API ends them', async () => {
    const backend = createInMemoryBackend(false)
    const app = createTestApp({ backend })
    await app.get('/')
    await backend.revokeAllSessions()

    const { status, location } = await app.get('/')
    assert.equal(status, 303)
    assert.equal(location, '/login')
    assert.equal(await app.authSession(), null)

    const { html } = await app.get('/login')
    assert.match(html, /Your session has expired\. Please log in again\./)
    const again = await app.get('/login')
    assert.doesNotMatch(again.html, /Your session has expired/, 'the notice shows once')
  })

  it('end a form post the same way', async () => {
    const backend = createInMemoryBackend(false)
    const app = createTestApp({ backend })
    await app.token()
    await app.get('/')
    await backend.revokeAllSessions()

    const { status, location } = await app.post(routes.tasks.create.href(), { title: 'Late' })
    assert.equal(status, 303)
    assert.equal(location, '/login')
  })

  it('store refreshed tokens, and a replayed older cookie still works', async () => {
    const app = createTestApp({ backend: createInMemoryBackend(false, 0) })
    await app.get('/')
    const older = app.cookie
    const before = await app.authSession()

    const { status } = await app.get('/')
    assert.equal(status, 200)
    assert.notEqual(await app.authSession(), before, 'the refreshed tokens are in the cookie')

    // Another tab sends the cookie from before the refresh: the refresh is shared, not repeated.
    app.cookie = older
    const replayed = await app.get('/')
    assert.equal(replayed.status, 200)
  })
})

describe('users', () => {
  it('see only their own tasks', async () => {
    const backend = createInMemoryBackend(false)
    const alice = createTestApp({ backend })
    const bob = createTestApp({ backend, signInAs: 'bob@example.com' })
    const task = await (await alice.tasks()).create('Alice’s task', null)

    const list = await bob.get('/')
    assert.match(list.html, /No tasks yet/)
    assert.match(list.html, /Signed in as <span class="font-medium">bob@example\.com<\/span>/)
    const show = await bob.get(routes.tasks.show.href({ id: task.id }))
    assert.equal(show.status, 404)
    assert.match(show.html, /Task not found\./)
  })
})
