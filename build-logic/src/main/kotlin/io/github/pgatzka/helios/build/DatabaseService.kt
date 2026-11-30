package io.github.pgatzka.helios.build

import org.gradle.api.services.BuildService
import org.gradle.api.services.BuildServiceParameters
import org.testcontainers.postgresql.PostgreSQLContainer

abstract class DatabaseService : BuildService<BuildServiceParameters.None>, AutoCloseable {

    private val container = PostgreSQLContainer("postgres:18-alpine")
        .withDatabaseName("codegen")
        .withUsername("codegen")
        .withPassword("codegen")

    fun getContainer(): PostgreSQLContainer {
        if (!container.isRunning) {
            container.start()
        }
        return container
    }

    override fun close() {
        container.stop()
    }

}