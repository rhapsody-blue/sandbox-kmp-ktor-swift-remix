package com.example.taskmanager.shared

/** Keeps the signed-in session between launches (the Keychain on iOS) or requests (a cookie on the web). */
interface TokenStorage {
    fun load(): StoredSession?

    fun save(session: StoredSession)

    fun clear()
}

/** A [TokenStorage] in memory: tests, previews, and one web request at a time. */
class InMemoryTokenStorage(initial: StoredSession? = null) : TokenStorage {
    var session: StoredSession? = initial
        private set

    override fun load(): StoredSession? = session

    override fun save(session: StoredSession) {
        this.session = session
    }

    override fun clear() {
        session = null
    }
}
