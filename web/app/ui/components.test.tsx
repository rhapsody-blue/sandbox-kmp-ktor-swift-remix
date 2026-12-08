import * as assert from 'remix/assert'
import { renderToString } from 'remix/component/server'
import { describe, it } from 'remix/test'
import { taskStatuses } from '#shared'

import { EmptyState } from '../actions/task-list-page.tsx'
import { TaskForm } from '../actions/tasks/task-form.tsx'
import { StatusBadge, TaskNotFound } from './tasks.tsx'

describe('StatusBadge', () => {
  it('shows each status label with its own colors', async () => {
    const html = await Promise.all(
      taskStatuses().map((status) =>
        renderToString(<StatusBadge task={{ status: status.value, statusLabel: status.label }} />),
      ),
    )
    assert.match(html[0], /bg-secondary[^"]*">To do</)
    assert.match(html[1], /bg-orange-50[^"]*">In progress</)
    assert.match(html[2], /bg-emerald-50[^"]*">Done</)
  })
})

describe('TaskForm', () => {
  const props = { action: '/tasks', submitLabel: 'Create task', cancelHref: '/', csrfToken: 'token' }

  it('links each error to its field', async () => {
    const html = await renderToString(
      <TaskForm
        {...props}
        values={{ title: '', description: '', status: 'TODO' }}
        errors={{ title: 'Title is required', status: 'Status must be one of TODO, IN_PROGRESS, DONE' }}
      />,
    )
    assert.match(html, /id="task_title"[^>]*aria-invalid="true" aria-describedby="task_title_error"/)
    assert.match(html, /<p id="task_title_error"[^>]*>Title is required<\/p>/)
    assert.match(html, /id="task_status"[^>]*aria-invalid="true" aria-describedby="task_status_error"/)
    assert.doesNotMatch(html, /id="task_description"[^>]*aria-invalid="/)
    assert.doesNotMatch(html, /task_description_error/)
    assert.match(html, /name="_csrf" value="token"/)
  })

  it('has no status field and no method override on create', async () => {
    const html = await renderToString(<TaskForm {...props} values={{ title: 'A', description: '' }} />)
    assert.doesNotMatch(html, /task_status/)
    assert.doesNotMatch(html, /name="_method"/)
    assert.doesNotMatch(html, /aria-invalid="/)
  })
})

describe('EmptyState and TaskNotFound', () => {
  it('render their messages', async () => {
    assert.match(await renderToString(<EmptyState />), /No tasks yet[\s\S]*Create a task to get started\./)
    const notFound = await renderToString(<TaskNotFound />)
    assert.match(notFound, /<title>Task not found \| Task Manager<\/title>/)
    assert.match(notFound, /role="alert"[\s\S]*Task not found\./)
  })
})
