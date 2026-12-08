import type { RenderFunction } from 'remix/middleware/render'
import { createController } from 'remix/router'
import { redirect } from 'remix/response/redirect'
import { fetchHealth, JsApiError, validateTask, type JsTask } from '#shared'

import { assets } from '../assets.ts'
import { apiUrl, taskApi } from '../data/task-api.ts'
import { routes } from '../routes.ts'
import { HomePage, type FormState } from './home-page.tsx'

async function apiStatus(): Promise<string> {
  try {
    return await fetchHealth(apiUrl)
  } catch {
    return 'unreachable'
  }
}

async function renderHome(render: RenderFunction, form: FormState, status = 200) {
  let tasks: JsTask[] = await taskApi.list()
  return render(<HomePage tasks={tasks} apiStatus={await apiStatus()} form={form} />, { status })
}

export default createController(routes, {
  actions: {
    async assets(context) {
      return (await assets.fetch(context.request)) ?? new Response('Not Found', { status: 404 })
    },
    async home(context) {
      return renderHome(context.render, { title: '', errors: {} })
    },
    async createTask(context) {
      let title = String(context.formData.get('title') ?? '')
      let description = String(context.formData.get('description') ?? '')
      let issues = validateTask(title, description)
      if (issues.length === 0) {
        try {
          await taskApi.create(title, description.trim() === '' ? null : description)
          return redirect(routes.home.href(), 303)
        } catch (error) {
          if (!(error instanceof JsApiError && error.kind === 'validation')) throw error
          issues = error.issues
        }
      }
      let errors = Object.fromEntries(issues.map((issue) => [issue.path, issue.message]))
      return renderHome(context.render, { title, errors }, 422)
    },
    async destroyTask(context) {
      try {
        await taskApi.delete(context.params.id)
      } catch (error) {
        if (!(error instanceof JsApiError && error.kind === 'notFound')) throw error
        return new Response('Task not found.', { status: 404 })
      }
      return redirect(routes.home.href(), 303)
    },
  },
})
