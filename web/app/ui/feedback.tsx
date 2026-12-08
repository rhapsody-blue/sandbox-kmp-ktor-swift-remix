import type { Handle, RemixNode } from 'remix/component'

import { button } from './classes.ts'
import { CircleAlert } from './icons.tsx'

// Alerts, ported from sandbox-dioxus (`components/feedback.rs`).

export function AlertMessage(handle: Handle<{ children?: RemixNode }>) {
  return () => (
    <div
      role="alert"
      class="grid w-full grid-cols-[auto_1fr] items-start gap-x-2 rounded-lg border bg-card px-2.5 py-2 text-left text-sm text-destructive"
    >
      <CircleAlert size={16} class="translate-y-0.5" />
      <div class="text-destructive/90">{handle.props.children}</div>
    </div>
  )
}

export const UNEXPECTED_ERROR = 'An unexpected error occurred. Please try again.'

export interface ErrorMessageProps {
  /** Defaults to "An unexpected error occurred. Please try again." */
  message?: string
  /** Where "Retry" goes (the page's own URL); no Retry link without it. */
  retryHref?: string
  class?: string
}

export function ErrorMessage(handle: Handle<ErrorMessageProps>) {
  return () => {
    const { message, retryHref } = handle.props
    return (
      <div class={handle.props.class}>
        <AlertMessage>
          <div class="flex flex-wrap items-center justify-between gap-3">
            <span>{message ?? UNEXPECTED_ERROR}</span>
            {retryHref && (
              <a href={retryHref} class={button('outline', 'form')}>
                Retry
              </a>
            )}
          </div>
        </AlertMessage>
      </div>
    )
  }
}
