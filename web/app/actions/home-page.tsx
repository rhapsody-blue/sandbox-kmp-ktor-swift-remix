import type { Handle } from 'remix/component'
import type { JsTask } from '#shared'

import { routes } from '../routes.ts'
import { Document } from './document.tsx'

export interface FormState {
  title: string
  errors: Record<string, string>
}

export interface HomePageProps {
  tasks: JsTask[]
  apiStatus: string
  form: FormState
}

// Phase 0 shell: lists tasks from `shared` (Kotlin/JS), creates one with a plain POST form, and
// deletes one through a native <dialog> opened with Invoker Commands (no JavaScript).
export function HomePage(handle: Handle<HomePageProps>) {
  return () => {
    let { tasks, apiStatus, form } = handle.props

    return (
      <Document title="Tasks">
        <main class="mx-auto max-w-2xl space-y-6 p-6">
          <header class="flex items-baseline justify-between">
            <h1 class="text-2xl font-semibold">Tasks</h1>
            <p class="text-sm text-gray-500">API: {apiStatus}</p>
          </header>

          <form
            method="post"
            action={routes.createTask.href()}
            class="space-y-3 rounded-lg border border-gray-200 bg-white p-4"
          >
            <label class="block space-y-1">
              <span class="text-sm font-medium">Title</span>
              <input
                name="title"
                value={form.title}
                aria-invalid={form.errors.title ? 'true' : undefined}
                aria-describedby={form.errors.title ? 'title-error' : undefined}
                class="block w-full rounded-md border border-gray-300 px-3 py-2"
              />
            </label>
            {form.errors.title && (
              <p id="title-error" class="text-sm text-red-600">
                {form.errors.title}
              </p>
            )}
            <button type="submit" class="rounded-md bg-blue-600 px-4 py-2 text-white">
              Create task
            </button>
          </form>

          <ul class="divide-y divide-gray-200 rounded-lg border border-gray-200 bg-white">
            {tasks.map((task) => {
              let dialogId = `delete-${task.id}`
              return (
                <li key={task.id} class="flex items-center justify-between gap-4 p-4">
                  <div>
                    <p class="font-medium">{task.title}</p>
                    <p class="text-sm text-gray-500">{task.statusLabel}</p>
                  </div>
                  <button
                    type="button"
                    commandfor={dialogId}
                    command="show-modal"
                    aria-label={`Delete ${task.title}`}
                    class="rounded-md border border-red-300 px-3 py-1 text-sm text-red-700"
                  >
                    Delete
                  </button>
                  <dialog
                    id={dialogId}
                    aria-labelledby={`${dialogId}-heading`}
                    class="m-auto rounded-lg p-6 backdrop:bg-black/40"
                  >
                    <h2 id={`${dialogId}-heading`} class="font-semibold">
                      Delete task?
                    </h2>
                    <p class="mt-2 text-sm text-gray-600">"{task.title}" will be permanently deleted.</p>
                    <form
                      method="post"
                      action={routes.destroyTask.href({ id: task.id })}
                      class="mt-4 flex justify-end gap-2"
                    >
                      <input type="hidden" name="_method" value="DELETE" />
                      <button
                        type="button"
                        commandfor={dialogId}
                        command="close"
                        class="rounded-md border border-gray-300 px-3 py-1"
                      >
                        Cancel
                      </button>
                      <button type="submit" class="rounded-md bg-red-600 px-3 py-1 text-white">
                        Delete
                      </button>
                    </form>
                  </dialog>
                </li>
              )
            })}
          </ul>
        </main>
      </Document>
    )
  }
}
