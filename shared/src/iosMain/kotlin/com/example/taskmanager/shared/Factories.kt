package com.example.taskmanager.shared

// Factories for Swift: Swift export has no default arguments, and building a Ktor `HttpClient`
// from Swift is awkward. The HTTP ones use the default client (Ktor's Darwin engine, `URLSession`).

/** [HttpTaskApi] that authenticates with [tokens]. */
fun createHttpTaskApi(baseUrl: String, tokens: TokenManager): TaskApi = HttpTaskApi(baseUrl, tokens)

fun createHttpAuthApi(baseUrl: String): AuthApi = HttpAuthApi(baseUrl)

/** [InMemoryAuthApi] with the development accounts (UI tests and previews). */
fun createInMemoryAuthApi(): AuthApi = InMemoryAuthApi()

fun createTokenManager(auth: AuthApi, storage: TokenStorage): TokenManager = TokenManager(auth, storage)

fun createInMemoryTokenStorage(): TokenStorage = InMemoryTokenStorage()

/** [KeychainTokenStorage] for the app's bundle identifier. */
fun createKeychainTokenStorage(service: String): TokenStorage = KeychainTokenStorage(service)
