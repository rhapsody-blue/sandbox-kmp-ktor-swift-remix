import type { Handle } from 'remix/component'
import { type JsTask, taskStatuses } from '#shared'

import { button, field } from '../../ui/classes.ts'
import { ErrorMessage } from '../../ui/feedback.tsx'
import { Check, ChevronDown } from '../../ui/icons.tsx'
import { CsrfField } from '../../ui/tasks.tsx'

/** What the form shows: the submitted values when it is shown again. */
export interface TaskFormValues {
  title: string
  description: string
  /** Only the edit form has a status. */
  status?: string
}

export function valuesOf(task: JsTask): TaskFormValues {
  return { title: task.title, description: task.description ?? '', status: task.status }
}

export function readTaskForm(form: FormData, withStatus: boolean): TaskFormValues {
  const text = (name: string) => {
    const value = form.get(name)
    return typeof value === 'string' ? value : ''
  }
  return {
    title: text('title'),
    description: text('description'),
    status: withStatus ? text('status') : undefined,
  }
}

/** The description to send: an empty one is left out on create and cleared on edit. */
export function descriptionOf(values: TaskFormValues): string | null {
  return values.description.trim() === '' ? null : values.description
}

export interface TaskFormProps {
  action: string
  /** `PUT` for the edit form (sent as `_method`); `POST` otherwise. */
  method?: 'POST' | 'PUT'
  values: TaskFormValues
  errors?: Record<string, string>
  /** Shows "An unexpected error occurred" above the fields. */
  failed?: boolean
  submitLabel: string
  cancelHref: string
  csrfToken: string
}

/**
 * The create form (no status) and the edit form (`values.status` set). The server validates with
 * `shared`'s rules first, then the API; issues of either appear on their fields. `novalidate`: the
 * browser's own checks would hide those messages. Ported from sandbox-dioxus (`TaskForm`).
 */
export function TaskForm(handle: Handle<TaskFormProps>) {
  return () => {
    const { action, method = 'POST', values, errors = {}, failed, submitLabel, cancelHref, csrfToken } = handle.props

    return (
      <form method="post" action={action} novalidate class="grid gap-5">
        {method !== 'POST' && <input type="hidden" name="_method" value={method} />}
        <CsrfField token={csrfToken} />
        {failed && <ErrorMessage />}

        <div class="grid gap-2 text-xs font-semibold text-foreground/80">
          <label for="task_title">
            Task name <span class="text-rose-600">*</span>
          </label>
          <input
            id="task_title"
            type="text"
            name="title"
            required
            value={values.title}
            placeholder="e.g. Prepare project proposal"
            class={field('h-9 py-1')}
            {...invalid(errors.title, 'task_title_error')}
          />
          <FieldError id="task_title_error" message={errors.title} />
        </div>

        <div class="grid gap-2 text-xs font-semibold text-foreground/80">
          <label for="task_description">
            Description <span class="ml-1 text-[11px] font-normal text-muted-foreground">Optional</span>
          </label>
          <textarea
            id="task_description"
            name="description"
            rows={5}
            placeholder="Add a few details to help you get started..."
            class={field('min-h-28 resize-y py-2')}
            value={values.description}
            {...invalid(errors.description, 'task_description_error')}
          />
          <FieldError id="task_description_error" message={errors.description} />
        </div>

        {values.status !== undefined && (
          <div class="grid gap-2 text-xs font-semibold text-foreground/80">
            <label for="task_status">Status</label>
            <div class="relative">
              <select
                id="task_status"
                name="status"
                class={field('h-9 appearance-none pr-8')}
                {...invalid(errors.status, 'task_status_error')}
              >
                {taskStatuses().map((status) => (
                  <option key={status.value} value={status.value} selected={status.value === values.status}>
                    {status.label}
                  </option>
                ))}
              </select>
              <ChevronDown
                size={16}
                class="pointer-events-none absolute top-1/2 right-2.5 -translate-y-1/2 text-muted-foreground"
              />
            </div>
            <FieldError id="task_status_error" message={errors.status} />
          </div>
        )}

        <div class="flex items-center justify-between gap-4 border-t pt-4 text-[10px] text-muted-foreground max-sm:flex-col max-sm:items-start">
          <span>
            <span class="text-rose-600">*</span> Required field
          </span>
          <div class="flex items-center gap-2 self-end">
            <a href={cancelHref} class={button('outline', 'form')}>
              Cancel
            </a>
            <button type="submit" class={button('default', 'form')}>
              <Check size={17} />
              {submitLabel}
            </button>
          </div>
        </div>
      </form>
    )
  }
}

function invalid(message: string | undefined, errorId: string) {
  return message ? { 'aria-invalid': 'true' as const, 'aria-describedby': errorId } : {}
}

function FieldError(handle: Handle<{ id: string; message?: string }>) {
  return () =>
    handle.props.message ? (
      <p id={handle.props.id} class="text-xs font-normal text-destructive">
        {handle.props.message}
      </p>
    ) : null
}
