package com.example.taskmanager.server

import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import org.flywaydb.core.Flyway
import org.jetbrains.exposed.v1.jdbc.Database

/** A connection pool for [url] with the migrations in `db/migration` applied. Close it to release the connections. */
class AppDatabase(url: DatabaseUrl, maximumPoolSize: Int = 10) : AutoCloseable {
    private val dataSource = HikariDataSource(
        HikariConfig().apply {
            jdbcUrl = url.jdbcUrl
            username = url.user
            password = url.password
            this.maximumPoolSize = maximumPoolSize
        },
    )

    val exposed: Database = Database.connect(dataSource)

    /** Applies pending migrations (`src/main/resources/db/migration`). */
    fun migrate() {
        Flyway.configure().dataSource(dataSource).load().migrate()
    }

    override fun close() = dataSource.close()
}
