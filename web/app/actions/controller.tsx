import { getCsrfToken } from 'remix/middleware/csrf'
import { createController } from 'remix/router'

import { assets } from '../assets.ts'
import { routes } from '../routes.ts'
import { TaskListPage } from './task-list-page.tsx'

export default createController(routes, {
  actions: {
    async assets(context) {
      return (await assets.fetch(context.request)) ?? new Response('Not Found', { status: 404 })
    },
    async home(context) {
      const tasks = await context.taskApi.list()
      return context.render(<TaskListPage tasks={tasks} csrfToken={getCsrfToken(context)} />)
    },
  },
})
