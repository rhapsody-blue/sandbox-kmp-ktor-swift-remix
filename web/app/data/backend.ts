import { createHttpBackend, type JsBackend } from '#shared'

/** Base URL of the Ktor API (without `/api`), e.g. `http://api:3011` inside Compose. */
export const apiUrl = process.env.API_URL ?? 'http://localhost:3011'

/** What the app needs from `shared`'s backend (tests combine in-memory and HTTP ones). */
export type Backend = Pick<JsBackend, 'signIn' | 'signOut' | 'connect'>

/** `shared`'s HTTP backend (Kotlin/JS) for the API at `API_URL`. */
export function defaultBackend(): Backend {
  return createHttpBackend(`${apiUrl}/api`)
}
