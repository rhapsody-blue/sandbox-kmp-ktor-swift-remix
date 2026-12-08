import type { Cookie } from 'remix/cookie'
import { asyncContext } from 'remix/middleware/async-context'
import { formData } from 'remix/middleware/form-data'
import { methodOverride } from 'remix/middleware/method-override'
import { Renderer, type RenderFunction, render } from 'remix/middleware/render'
import { staticFiles } from 'remix/middleware/static'
import { createRouter, type RouterContext } from 'remix/router'

import { loginController } from './actions/auth/controller.tsx'
import controller from './actions/controller.tsx'
import tasksController from './actions/tasks/controller.tsx'
import { assets } from './assets.ts'
import { type Backend, defaultBackend } from './data/backend.ts'
import { authentication } from './middleware/auth.ts'
import { createSessionCookie, csrfProtection } from './middleware/csrf.ts'
import { renderErrors } from './middleware/errors.tsx'
import { securityHeaders } from './middleware/security-headers.ts'
import { routes } from './routes.ts'
import { NotFoundPage } from './ui/error-pages.tsx'

export interface AppRouterOptions {
  backend: Backend
  sessionCookie: Cookie
}

/** The app with its dependencies passed in, so tests can use an in-memory backend. */
export function createAppRouter(options: AppRouterOptions) {
  const router = createRouter({
    middleware: [
      ...securityHeaders(),
      staticFiles('./public', { index: false }),
      formData(),
      // `_method=PUT` / `_method=DELETE` in a POST form reaches the `update` / `destroy` routes.
      methodOverride(),
      ...csrfProtection(options.sessionCookie),
      // Lets the sidebar read the signed-in account (`currentAccount()`).
      asyncContext(),
      render({ assets }),
      renderErrors(),
      ...authentication(options.backend),
    ],
    defaultHandler(context) {
      const render = context.get(Renderer) as RenderFunction
      return render(<NotFoundPage />, { status: 404 })
    },
  })

  router.map(routes, controller)
  router.map(routes.login, loginController)
  router.map(routes.tasks, tasksController)
  return router
}

export const router = createAppRouter({ backend: defaultBackend(), sessionCookie: createSessionCookie() })

export type AppContext = RouterContext<typeof router>

declare module 'remix' {
  interface RouterTypes {
    context: AppContext
  }
}
