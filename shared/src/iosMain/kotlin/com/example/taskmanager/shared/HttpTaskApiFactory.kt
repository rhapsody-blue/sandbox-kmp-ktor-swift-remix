package com.example.taskmanager.shared

/**
 * [HttpTaskApi] with the default client (Ktor's Darwin engine, `URLSession`). Swift export has no
 * default arguments, and building a Ktor `HttpClient` from Swift is awkward.
 */
fun createHttpTaskApi(baseUrl: String): TaskApi = HttpTaskApi(baseUrl)
