import { getCsrfToken } from 'remix/middleware/csrf'
import { redirect } from 'remix/response/redirect'
import { createController } from 'remix/router'
import { type JsTask, type JsTaskApi, type JsValidationIssue, validateTask } from '#shared'

import { errorKind, fieldErrors, isApiError } from '../../data/api-errors.ts'
import { routes } from '../../routes.ts'
import { TaskNotFound } from '../../ui/tasks.tsx'
import { EditTaskPage, NewTaskPage, TaskDetailPage } from './pages.tsx'
import { descriptionOf, readTaskForm, valuesOf } from './task-form.tsx'

// Forms post and redirect (303) on success. Invalid input is shown again with its errors (422): first
// `shared`'s rules, then the API's 400 issues. An unknown task is "Task not found." (404); other
// failures on save keep the input and show an alert (500); an ended session goes back to the login page
// (`authenticate()`); everything else reaches `renderErrors()`.

export default createController(routes.tasks, {
  actions: {
    new(context) {
      return context.render(<NewTaskPage values={{ title: '', description: '' }} csrfToken={getCsrfToken(context)} />)
    },

    async create(context) {
      const values = readTaskForm(context.formData, false)
      const csrfToken = getCsrfToken(context)
      let issues: readonly JsValidationIssue[] = validateTask(values.title, values.description)
      if (issues.length === 0) {
        try {
          const task = await context.taskApi.create(values.title, descriptionOf(values))
          return redirect(routes.tasks.show.href({ id: task.id }), 303)
        } catch (error) {
          if (isApiError(error, 'unauthorized')) throw error
          if (!isApiError(error, 'validation')) {
            logSaveFailure('create', error)
            return context.render(<NewTaskPage values={values} failed csrfToken={csrfToken} />, { status: 500 })
          }
          issues = error.issues
        }
      }
      return context.render(<NewTaskPage values={values} errors={fieldErrors(issues)} csrfToken={csrfToken} />, {
        status: 422,
      })
    },

    async show(context) {
      const task = await findTask(context.taskApi, context.params.id)
      if (!task) return context.render(<TaskNotFound />, { status: 404 })
      return context.render(<TaskDetailPage task={task} csrfToken={getCsrfToken(context)} />)
    },

    async edit(context) {
      const task = await findTask(context.taskApi, context.params.id)
      if (!task) return context.render(<TaskNotFound />, { status: 404 })
      return context.render(<EditTaskPage id={task.id} values={valuesOf(task)} csrfToken={getCsrfToken(context)} />)
    },

    async update(context) {
      const { id } = context.params
      const values = readTaskForm(context.formData, true)
      const csrfToken = getCsrfToken(context)
      let issues: readonly JsValidationIssue[] = validateTask(values.title, values.description)
      if (issues.length === 0) {
        try {
          // An unknown status is rejected by `update` as a validation error.
          await context.taskApi.update(id, values.title, descriptionOf(values), values.status ?? '')
          return redirect(routes.tasks.show.href({ id }), 303)
        } catch (error) {
          if (isApiError(error, 'notFound')) return context.render(<TaskNotFound />, { status: 404 })
          if (isApiError(error, 'unauthorized')) throw error
          if (!isApiError(error, 'validation')) {
            logSaveFailure('update', error)
            return context.render(<EditTaskPage id={id} values={values} failed csrfToken={csrfToken} />, {
              status: 500,
            })
          }
          issues = error.issues
        }
      }
      return context.render(
        <EditTaskPage id={id} values={values} errors={fieldErrors(issues)} csrfToken={csrfToken} />,
        { status: 422 },
      )
    },

    async destroy(context) {
      try {
        await context.taskApi.delete(context.params.id)
      } catch (error) {
        // Already gone (deleted in another tab): the outcome the user asked for.
        if (!isApiError(error, 'notFound')) throw error
      }
      return redirect(routes.home.href(), 303)
    },
  },
})

/** The task, or `null` when the API says it doesn't exist. Other failures propagate. */
async function findTask(api: JsTaskApi, id: string): Promise<JsTask | null> {
  try {
    return await api.get(id)
  } catch (error) {
    if (isApiError(error, 'notFound')) return null
    throw error
  }
}

function logSaveFailure(action: string, error: unknown) {
  console.error(`task.${action}_failed error_kind=${errorKind(error)}`)
}
