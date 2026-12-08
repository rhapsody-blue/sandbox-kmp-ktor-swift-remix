import { createContextKey, type Middleware } from 'remix/router'
import type { JsTaskApi } from '#shared'

export const TaskApi = createContextKey<JsTaskApi>()

/** Makes `api` available to actions as `context.taskApi` (tests pass an in-memory one). */
export function provideTaskApi(api: JsTaskApi): Middleware<{
  key: typeof TaskApi
  value: JsTaskApi
  property: 'taskApi'
}> {
  return (context, next) => {
    context.set(TaskApi, api, { property: 'taskApi' })
    return next()
  }
}
