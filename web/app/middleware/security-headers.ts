import { csp } from 'remix/middleware/csp'
import type { Middleware } from 'remix/router'

/** Sent with every response: pages, redirects, static files, and errors. */
export const SECURITY_HEADERS: Readonly<Record<string, string>> = {
  'X-Content-Type-Options': 'nosniff',
  'Referrer-Policy': 'strict-origin-when-cross-origin',
  'X-Frame-Options': 'DENY',
}

/**
 * The CSP for HTML responses. Pages send no JavaScript and no inline styles (see `Document`), so
 * everything but the stylesheet, the favicon, and same-origin form posts is denied. Adding a
 * browser runtime or an inline `<style>` means loosening this (with `getCspNonce`).
 */
export const CONTENT_SECURITY_POLICY = {
  defaultSrc: ["'none'"],
  styleSrc: ["'self'"],
  imgSrc: ["'self'"],
  formAction: ["'self'"],
  baseUri: ["'none'"],
  frameAncestors: ["'none'"],
}

export function securityHeaders() {
  return [addHeaders(), csp({ policy: CONTENT_SECURITY_POLICY })] as const
}

function addHeaders(): Middleware {
  return async (_context, next) => {
    const response = await next()
    // A copy: some responses (e.g. `Response.redirect`) have immutable headers.
    const headers = new Headers(response.headers)
    for (const [name, value] of Object.entries(SECURITY_HEADERS)) headers.set(name, value)
    return new Response(response.body, { status: response.status, statusText: response.statusText, headers })
  }
}
