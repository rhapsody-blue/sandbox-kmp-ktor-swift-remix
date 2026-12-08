import { createHttpTaskApi, type JsTaskApi } from '#shared'

/** Base URL of the Ktor API (without `/api`), e.g. `http://api:3011` inside Compose. */
export const apiUrl = process.env.API_URL ?? 'http://localhost:3011'

/** The app's `TaskApi`: `shared`'s HTTP client (Kotlin/JS) for the API at `API_URL`. */
export function defaultTaskApi(): JsTaskApi {
  return createHttpTaskApi(`${apiUrl}/api`)
}
