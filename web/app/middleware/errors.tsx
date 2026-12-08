import { Renderer, type RenderFunction } from 'remix/middleware/render'
import type { Middleware } from 'remix/router'

import { errorKind } from '../data/api-errors.ts'
import { ErrorPage } from '../ui/error-pages.tsx'

/**
 * Turns an exception from an action (an unreachable API, a 5xx, a bug) into the "unexpected error"
 * page with HTTP 500. Install it after `render()`. Only the error's kind is logged: messages can
 * contain URLs or response data.
 */
export function renderErrors(): Middleware {
  return async (context, next) => {
    try {
      return await next()
    } catch (error) {
      if (context.request.signal.aborted) throw error
      console.error(
        `request.failed method=${context.method} path=${context.url.pathname} error_kind=${errorKind(error)}`,
      )
      const render = context.get(Renderer) as RenderFunction
      const retryHref = context.method === 'GET' ? context.url.pathname + context.url.search : undefined
      return render(<ErrorPage retryHref={retryHref} />, { status: 500 })
    }
  }
}
