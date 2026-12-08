import * as assert from 'remix/assert'
import { describe, it } from 'remix/test'

import { routes } from '../../routes.ts'
import { createTestApp, unreachableBackend } from '../../testing.ts'

const MISSING_ID = '0196f0b4-8a4e-7c1a-9b2f-2d1e0c9a7b11'

describe('creating a task', () => {
  it('shows the form', async () => {
    const app = createTestApp()
    const { status, html } = await app.get(routes.tasks.new.href())

    assert.equal(status, 200)
    assert.match(html, /<title>New task \| Task Manager<\/title>/)
    assert.match(html, /<form method="post" action="\/tasks" novalidate/)
    assert.doesNotMatch(html, /name="status"/)
  })

  it('redirects to the new task (303)', async () => {
    const app = createTestApp()
    const { status, location } = await app.post(routes.tasks.create.href(), { title: '  Write docs ', description: '' })

    const [task] = await (await app.tasks()).list()
    assert.equal(status, 303)
    assert.equal(location, routes.tasks.show.href({ id: task.id }))
    assert.equal(task.title, 'Write docs')
    assert.equal(task.description, null)
    assert.equal(task.status, 'TODO')
  })

  it('shows validation errors with the input kept (422)', async () => {
    const app = createTestApp()
    const { status, html } = await app.post(routes.tasks.create.href(), {
      title: ' ',
      description: 'x'.repeat(2001),
    })

    assert.equal(status, 422)
    assert.match(html, /<p id="task_title_error"[^>]*>Title is required<\/p>/)
    assert.match(html, /Description must be 2000 characters or fewer/)
    assert.match(html, /id="task_title"[^>]*aria-invalid="true" aria-describedby="task_title_error"/)
    assert.match(html, /x{2001}<\/textarea>/)
    assert.equal((await (await app.tasks()).list()).length, 0)
  })

  it('keeps the input and shows an alert when the API is unreachable (500)', async () => {
    const app = createTestApp({ backend: unreachableBackend() })
    const { status, html } = await app.post(routes.tasks.create.href(), { title: 'Keep me', description: 'And me' })

    assert.equal(status, 500)
    assert.match(html, /role="alert"/)
    assert.match(html, /An unexpected error occurred/)
    assert.match(html, /value="Keep me"/)
    assert.match(html, />And me<\/textarea>/)
  })
})

describe('task details', () => {
  it('shows the task with its actions', async () => {
    const app = createTestApp()
    const task = await (await app.tasks()).create('Read <docs> & "notes"', null)
    const { status, html } = await app.get(routes.tasks.show.href({ id: task.id }))

    assert.equal(status, 200)
    assert.match(html, /<title>Read &lt;docs&gt; &amp; (&quot;|")notes(&quot;|") \| Task Manager<\/title>/)
    assert.match(html, /No description has been added\./)
    assert.match(html, /To do/)
    assert.match(html, new RegExp(`href="/tasks/${task.id}/edit"`))
    assert.match(html, /command="show-modal"/)
  })

  it('shows "Task not found." with 404 for unknown ids', async () => {
    const app = createTestApp()
    for (const id of [MISSING_ID, 'not-a-uuid']) {
      const { status, html } = await app.get(routes.tasks.show.href({ id }))
      assert.equal(status, 404)
      assert.match(html, /Task not found\./)
      assert.match(html, /<aside/, 'inside the sidebar layout')
    }
  })
})

describe('editing a task', () => {
  it('shows the form with the current values', async () => {
    const app = createTestApp()
    const task = await (await app.tasks()).create('Edit me', 'Notes')
    const { status, html } = await app.get(routes.tasks.edit.href({ id: task.id }))

    assert.equal(status, 200)
    assert.match(html, /<title>Edit task \| Task Manager<\/title>/)
    assert.match(html, /name="_method" value="PUT"/)
    assert.match(html, /value="Edit me"/)
    assert.match(html, />Notes<\/textarea>/)
    assert.match(html, /<option value="TODO" selected/)
    assert.match(html, />In progress</)
  })

  it('saves the changes and redirects to the task (303)', async () => {
    const app = createTestApp()
    const task = await (await app.tasks()).create('Edit me', 'Notes')
    const { status, location } = await app.post(routes.tasks.update.href({ id: task.id }), {
      _method: 'PUT',
      title: 'Edited',
      description: '',
      status: 'IN_PROGRESS',
    })

    const saved = await (await app.tasks()).get(task.id)
    assert.equal(status, 303)
    assert.equal(location, routes.tasks.show.href({ id: task.id }))
    assert.equal(saved.title, 'Edited')
    assert.equal(saved.description, null)
    assert.equal(saved.status, 'IN_PROGRESS')
  })

  it('shows validation errors, including an unknown status (422)', async () => {
    const app = createTestApp()
    const task = await (await app.tasks()).create('Edit me', null)
    const path = routes.tasks.update.href({ id: task.id })

    const blank = await app.post(path, { _method: 'PUT', title: '', description: '', status: 'DONE' })
    assert.equal(blank.status, 422)
    assert.match(blank.html, /Title is required/)
    assert.match(blank.html, /<option value="DONE" selected/)

    const unknown = await app.post(path, { _method: 'PUT', title: 'Fine', description: '', status: 'ARCHIVED' })
    assert.equal(unknown.status, 422)
    assert.match(unknown.html, /<p id="task_status_error"[^>]*>Status must be one of TODO, IN_PROGRESS, DONE<\/p>/)
    assert.equal((await (await app.tasks()).get(task.id)).title, 'Edit me')
  })

  it('shows "Task not found." (404) for an unknown task', async () => {
    const app = createTestApp()
    assert.equal((await app.get(routes.tasks.edit.href({ id: MISSING_ID }))).status, 404)

    const { status, html } = await app.post(routes.tasks.update.href({ id: MISSING_ID }), {
      _method: 'PUT',
      title: 'A',
      description: '',
      status: 'TODO',
    })
    assert.equal(status, 404)
    assert.match(html, /Task not found\./)
  })
})

describe('deleting a task', () => {
  it('deletes it and redirects to the list (303)', async () => {
    const app = createTestApp()
    const task = await (await app.tasks()).create('Remove me', null)
    const { status, location } = await app.post(routes.tasks.destroy.href({ id: task.id }), { _method: 'DELETE' })

    assert.equal(status, 303)
    assert.equal(location, routes.home.href())
    assert.equal((await (await app.tasks()).list()).length, 0)
  })

  it('treats an already deleted task as deleted', async () => {
    const app = createTestApp()
    const { status, location } = await app.post(routes.tasks.destroy.href({ id: MISSING_ID }), { _method: 'DELETE' })

    assert.equal(status, 303)
    assert.equal(location, routes.home.href())
  })

  it('shows the unexpected error without Retry when the API is unreachable (500)', async () => {
    const app = createTestApp({ backend: unreachableBackend() })
    const { status, html } = await app.post(routes.tasks.destroy.href({ id: MISSING_ID }), { _method: 'DELETE' })

    assert.equal(status, 500)
    assert.match(html, /An unexpected error occurred/)
    assert.doesNotMatch(html, />Retry</)
    assert.match(html, /Back to tasks/)
  })
})
