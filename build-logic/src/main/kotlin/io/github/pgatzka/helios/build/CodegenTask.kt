package io.github.pgatzka.helios.build

import org.flywaydb.core.Flyway
import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.Property
import org.gradle.api.services.ServiceReference
import org.gradle.api.tasks.*
import org.jooq.codegen.GenerationTool
import org.jooq.meta.jaxb.*
import org.jooq.meta.jaxb.Target
import org.testcontainers.postgresql.PostgreSQLContainer

abstract class CodegenTask : DefaultTask() {

    init {
        group = "domain"
        inputDirectory.convention(project.layout.projectDirectory.dir("src/main/resources/db/migration"))
        outputDirectory.convention(project.layout.buildDirectory.dir("generated-sources/jooq"))
    }

    @get:ServiceReference("databaseService")
    abstract val databaseService: Property<DatabaseService>

    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    @get:IgnoreEmptyDirectories
    abstract val inputDirectory: DirectoryProperty

    @get:OutputDirectory
    abstract val outputDirectory: DirectoryProperty

    @TaskAction
    fun run() {
        val container = databaseService.get().getContainer()

        migrate(container)
        generate(container)
    }

    private fun migrate(container: PostgreSQLContainer) {
        Flyway.configure()
            .dataSource(container.jdbcUrl, container.username, container.password)
            .baselineOnMigrate(true)
            .locations("filesystem:${inputDirectory.get().asFile.absolutePath}")
            .load()
            .migrate()
    }

    private fun generate(container: PostgreSQLContainer) {
        val configuration = Configuration()
            .withJdbc(
                Jdbc()
                    .withUrl(container.jdbcUrl)
                    .withUser(container.username)
                    .withPassword(container.password)
            )
            .withGenerator(
                Generator()
                    .withDatabase(
                        Database()
                            .withInputSchema("public")
                            .withExcludes("flyway_schema_history")
                    )
                    .withTarget(
                        Target()
                            .withPackageName("io.github.pgatzka.helios.jooq")
                            .withDirectory(outputDirectory.get().asFile.absolutePath)
                    )
                    .withGenerate(
                        Generate()
                            .withFluentSetters(true)
                    )
            )

        GenerationTool.generate(configuration)
    }

}