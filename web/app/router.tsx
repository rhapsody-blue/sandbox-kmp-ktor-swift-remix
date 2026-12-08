import { createRouter, type RouterContext } from 'remix/router'
import type { Cookie } from 'remix/cookie'
import { Renderer, render, type RenderFunction } from 'remix/middleware/render'
import { formData } from 'remix/middleware/form-data'
import { methodOverride } from 'remix/middleware/method-override'
import { staticFiles } from 'remix/middleware/static'
import type { JsTaskApi } from '#shared'

import controller from './actions/controller.tsx'
import tasksController from './actions/tasks/controller.tsx'
import { assets } from './assets.ts'
import { createSessionCookie, csrfProtection } from './middleware/csrf.ts'
import { renderErrors } from './middleware/errors.tsx'
import { provideTaskApi } from './middleware/task-api.ts'
import { defaultTaskApi } from './data/task-api.ts'
import { routes } from './routes.ts'
import { NotFoundPage } from './ui/error-pages.tsx'

export interface AppRouterOptions {
  taskApi: JsTaskApi
  sessionCookie: Cookie
}

/** The app with its dependencies passed in, so tests can use an in-memory `TaskApi`. */
export function createAppRouter(options: AppRouterOptions) {
  let router = createRouter({
    middleware: [
      staticFiles('./public', { index: false }),
      formData(),
      // `_method=PUT` / `_method=DELETE` in a POST form reaches the `update` / `destroy` routes.
      methodOverride(),
      ...csrfProtection(options.sessionCookie),
      render({ assets }),
      renderErrors(),
      provideTaskApi(options.taskApi),
    ],
    defaultHandler(context) {
      let render = context.get(Renderer) as RenderFunction
      return render(<NotFoundPage />, { status: 404 })
    },
  })

  router.map(routes, controller)
  router.map(routes.tasks, tasksController)
  return router
}

export const router = createAppRouter({ taskApi: defaultTaskApi(), sessionCookie: createSessionCookie() })

export type AppContext = RouterContext<typeof router>

declare module 'remix' {
  interface RouterTypes {
    context: AppContext
  }
}
