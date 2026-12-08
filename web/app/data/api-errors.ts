import { JsApiError, type JsValidationIssue } from '#shared'

/** Whether `error` is a `JsApiError` of `kind` (`"validation"`, `"notFound"`, ...). */
export function isApiError(error: unknown, kind: string): error is JsApiError {
  return error instanceof JsApiError && error.kind === kind
}

/** Field errors for a form: the first message per path. */
export function fieldErrors(issues: readonly JsValidationIssue[]): Record<string, string> {
  const errors: Record<string, string> = {}
  for (const issue of issues) errors[issue.path] ??= issue.message
  return errors
}

/** A short, safe description of a failure for logs: the API error's kind (and status), or the class. */
export function errorKind(error: unknown): string {
  if (error instanceof JsApiError) return error.status == null ? error.kind : `${error.kind}.${error.status}`
  return error instanceof Error ? error.name : typeof error
}
