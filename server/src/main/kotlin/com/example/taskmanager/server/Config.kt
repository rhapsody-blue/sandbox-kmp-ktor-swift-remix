package com.example.taskmanager.server

import java.net.URI

/**
 * Settings from the environment: `PORT` (default 3011), `DATABASE_URL`, and `JWT_SECRET` (the HS256 key
 * for access tokens, at least 32 bytes). `LOG_LEVEL` is read by logback.xml.
 */
data class Config(val port: Int, val database: DatabaseUrl, val jwtSecret: String) {
    override fun toString(): String = "Config(port=$port, database=$database)"

    companion object {
        fun fromEnv(env: Map<String, String> = System.getenv()): Config = Config(
            port = env["PORT"]?.toInt() ?: 3011,
            database = databaseFromEnv(env),
            jwtSecret = env["JWT_SECRET"] ?: error("JWT_SECRET is not set"),
        )

        fun databaseFromEnv(env: Map<String, String> = System.getenv()): DatabaseUrl =
            DatabaseUrl.parse(env["DATABASE_URL"] ?: error("DATABASE_URL is not set"))
    }
}

/** A `postgresql://user:password@host:port/database` URL split into what JDBC needs. */
data class DatabaseUrl(val jdbcUrl: String, val user: String?, val password: String?) {
    /** The same server with another database, e.g. a test database. */
    fun withDatabase(name: String): DatabaseUrl = copy(jdbcUrl = jdbcUrl.substringBeforeLast('/') + "/" + name)

    override fun toString(): String = "DatabaseUrl($jdbcUrl)"

    companion object {
        fun parse(url: String): DatabaseUrl {
            val uri = URI(url)
            require(uri.scheme == "postgresql" || uri.scheme == "postgres") {
                "DATABASE_URL must be a postgresql:// URL"
            }
            val (user, password) = uri.rawUserInfo?.split(':', limit = 2)?.map {
                java.net.URLDecoder.decode(it, Charsets.UTF_8)
            }
                .let { it?.getOrNull(0) to it?.getOrNull(1) }
            val port = if (uri.port == -1) 5432 else uri.port
            val query = uri.rawQuery?.let { "?$it" }.orEmpty()
            return DatabaseUrl("jdbc:postgresql://${uri.host}:$port${uri.rawPath}$query", user, password)
        }
    }
}
