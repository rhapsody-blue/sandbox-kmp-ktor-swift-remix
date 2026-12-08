import * as assert from 'remix/assert'
import { describe, it } from 'remix/test'

import { routes } from '../routes.ts'
import { createTestApp, unreachableBackend } from '../testing.ts'

describe('task list', () => {
  it('shows the empty state without tasks', async () => {
    const app = createTestApp()
    const { status, html } = await app.get(routes.home.href())

    assert.equal(status, 200)
    assert.match(html, /<title>Task Manager<\/title>/)
    assert.match(html, /No tasks yet/)
    assert.match(html, /href="\/tasks\/new"[^>]*>Create task</)
  })

  it('lists tasks newest first with their status and a delete dialog per row', async () => {
    const app = createTestApp()
    const first = await (await app.tasks()).create('First', 'Details')
    await (await app.tasks()).create('Second', null)

    const { status, html } = await app.get(routes.home.href())

    assert.equal(status, 200)
    assert.ok(html.indexOf('Second') < html.indexOf('First'), 'newest first')
    assert.match(html, /Details/)
    assert.match(html, /To do/)
    assert.match(html, new RegExp(`href="/tasks/${first.id}"`))
    assert.match(html, /aria-label="Delete First"/)
    assert.match(html, new RegExp(`<dialog id="delete-task-${first.id}"`))
    assert.match(html, /Delete “First”\? This action cannot be undone\./)
    assert.match(html, /name="_method" value="DELETE"/)
  })

  it('shows the unexpected error with Retry when the API is unreachable', async () => {
    const app = createTestApp({ backend: unreachableBackend() })
    const { status, html } = await app.get('/?page=1')

    assert.equal(status, 500)
    assert.match(html, /<title>Error \| Task Manager<\/title>/)
    assert.match(html, /An unexpected error occurred\. Please try again\./)
    assert.match(html, /href="\/\?page=1"[^>]*>Retry</)
    assert.match(html, /<aside/, 'inside the sidebar layout')
  })
})

describe('unknown URLs', () => {
  it('render "Page not found" with 404 and no sidebar', async () => {
    const app = createTestApp()
    const { status, html } = await app.get('/nope')

    assert.equal(status, 404)
    assert.match(html, /<title>Page not found \| Task Manager<\/title>/)
    assert.match(html, /We couldn’t find the page you were looking for\./)
    assert.doesNotMatch(html, /<aside/)
  })
})

describe('cross-site request protection', () => {
  it('rejects a form post without the CSRF token', async () => {
    const app = createTestApp()
    await app.token() // a session exists, but the form omits its token
    const { status } = await app.request(routes.tasks.create.href(), {
      method: 'POST',
      body: new URLSearchParams({ title: 'Sneaky' }),
    })

    assert.equal(status, 403)
    assert.equal((await (await app.tasks()).list()).length, 0)
  })

  it('rejects a cross-site form post even with a token', async () => {
    const app = createTestApp()
    const { status } = await app.post(
      routes.tasks.create.href(),
      { title: 'Sneaky' },
      { 'Sec-Fetch-Site': 'cross-site' },
    )

    assert.equal(status, 403)
    assert.equal((await (await app.tasks()).list()).length, 0)
  })
})
