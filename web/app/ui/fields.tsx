import type { Handle } from 'remix/component'

/** `aria-invalid` and `aria-describedby` for a field with an error. */
export function invalid(message: string | undefined, errorId: string) {
  return message ? { 'aria-invalid': 'true' as const, 'aria-describedby': errorId } : {}
}

/** A field's error message, linked from the field with [invalid]. */
export function FieldError(handle: Handle<{ id: string; message?: string }>) {
  return () =>
    handle.props.message ? (
      <p id={handle.props.id} class="text-xs font-normal text-destructive">
        {handle.props.message}
      </p>
    ) : null
}
