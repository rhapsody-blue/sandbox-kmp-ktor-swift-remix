import { getCsrfToken } from 'remix/middleware/csrf'
import { redirect } from 'remix/response/redirect'
import { createController } from 'remix/router'
import { Session } from 'remix/session'

import { assets } from '../assets.ts'
import { AUTH_SESSION_KEY } from '../middleware/auth.ts'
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
    /** Revokes the tokens at the API (failures are ignored) and drops the whole session. */
    async logout(context) {
      const session = context.get(Session)
      const stored = session.get(AUTH_SESSION_KEY)
      if (typeof stored === 'string') await context.backend.signOut(stored)
      session.destroy()
      return redirect(routes.login.index.href(), 303)
    },
  },
})
