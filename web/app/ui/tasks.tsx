import type { Handle } from 'remix/component'
import type { JsTask } from '#shared'

import { routes } from '../routes.ts'
import { button, type ButtonSize, type ButtonVariant } from './classes.ts'
import { AlertMessage } from './feedback.tsx'
import { AppLayout } from './layout.tsx'
import { BackLink, PageContent } from './page.tsx'
import { Trash } from './icons.tsx'

// Task components shared by the list and the task pages, ported from sandbox-dioxus
// (`components/tasks.rs`).

const STATUS_COLORS: Record<string, string> = {
  TODO: 'bg-secondary text-secondary-foreground',
  IN_PROGRESS: 'bg-orange-50 text-orange-700',
  DONE: 'bg-emerald-50 text-emerald-700',
}

export function StatusBadge(handle: Handle<{ task: Pick<JsTask, 'status' | 'statusLabel'> }>) {
  return () => {
    let { status, statusLabel } = handle.props.task
    return (
      <span
        class={`inline-flex h-5 w-fit shrink-0 items-center justify-center rounded-4xl px-2 py-1 text-[10px] font-medium whitespace-nowrap ${STATUS_COLORS[status] ?? STATUS_COLORS.TODO}`}
      >
        {statusLabel}
      </span>
    )
  }
}

/** The hidden field `csrf()` checks on every form post. */
export function CsrfField(handle: Handle<{ token: string }>) {
  return () => <input type="hidden" name="_csrf" value={handle.props.token} />
}

export interface DeleteTaskButtonProps {
  task: Pick<JsTask, 'id' | 'title'>
  csrfToken: string
  /** `icon`: the list row's trash button; `button`: "Delete" on the detail page. */
  variant?: 'icon' | 'button'
}

/**
 * A delete button and its confirmation `<dialog>`, opened and closed with Invoker Commands (no
 * JavaScript). "Delete task" posts a `DELETE` (method override) to the task.
 */
export function DeleteTaskButton(handle: Handle<DeleteTaskButtonProps>) {
  return () => {
    let { task, csrfToken, variant = 'button' } = handle.props
    let dialogId = `delete-task-${task.id}`
    let [buttonVariant, size]: [ButtonVariant, ButtonSize] =
      variant === 'icon' ? ['ghost', 'icon'] : ['destructiveOutline', 'default']

    return (
      <>
        <button
          type="button"
          commandfor={dialogId}
          command="show-modal"
          aria-label={`Delete ${task.title}`}
          class={button(buttonVariant, size)}
        >
          <Trash size={16} />
          {variant === 'button' && 'Delete'}
        </button>
        <dialog
          id={dialogId}
          role="alertdialog"
          aria-labelledby={`${dialogId}-title`}
          aria-describedby={`${dialogId}-message`}
          class="m-auto w-[calc(100%-2rem)] max-w-sm rounded-xl bg-popover p-4 text-left whitespace-normal text-popover-foreground shadow-lg ring-1 ring-foreground/10 backdrop:bg-black/10 backdrop:backdrop-blur-xs"
        >
          <form method="post" action={routes.tasks.destroy.href({ id: task.id })} class="grid gap-4">
            <input type="hidden" name="_method" value="DELETE" />
            <CsrfField token={csrfToken} />
            <div class="grid gap-1.5">
              <h2 id={`${dialogId}-title`} class="text-base font-medium">
                Delete task?
              </h2>
              <p id={`${dialogId}-message`} class="text-sm break-words text-muted-foreground">
                Delete “{task.title}”? This action cannot be undone.
              </p>
            </div>
            <div class="-mx-4 -mb-4 flex flex-col-reverse gap-2 rounded-b-xl border-t bg-muted/50 p-4 sm:flex-row sm:justify-end">
              <button
                type="button"
                commandfor={dialogId}
                command="close"
                autofocus
                class={button('outline')}
              >
                Cancel
              </button>
              <button type="submit" class={button('destructive')}>
                Delete task
              </button>
            </div>
          </form>
        </dialog>
      </>
    )
  }
}

/** A task id that doesn't exist (HTTP 404), inside the sidebar layout. */
export function TaskNotFound() {
  return () => (
    <AppLayout title="Task not found">
      <PageContent narrow>
        <BackLink href={routes.home.href()} label="Back to tasks" />
        <AlertMessage>Task not found.</AlertMessage>
      </PageContent>
    </AppLayout>
  )
}
