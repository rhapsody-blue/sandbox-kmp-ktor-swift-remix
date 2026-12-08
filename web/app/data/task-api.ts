import { createInMemoryTaskApi } from '#shared'

/** Base URL of the Ktor API, e.g. `http://api:3011` inside Compose. */
export const apiUrl = process.env.API_URL ?? 'http://localhost:3011'

// Phase 0: in-memory tasks from `shared` (Kotlin/JS). Phase 3 switches to the HTTP client.
export const taskApi = createInMemoryTaskApi(true)
