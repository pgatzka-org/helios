import io.github.pgatzka.helios.build.CodegenTask
import io.github.pgatzka.helios.build.DatabaseService

plugins {
    id("helios.java")
    alias(libs.plugins.io.spring.dependency.management)
    alias(libs.plugins.org.springframework.boot)
}

val mockitoAgent: Configuration = configurations.create("mockitoAgent") {
    isTransitive = false
}

dependencies {
    developmentOnly(libs.bundles.domain.developmentOnly)
    implementation(libs.bundles.domain.implementation)
    runtimeOnly(libs.bundles.domain.runtimeOnly)
    testImplementation(libs.bundles.domain.testImplementation)
    testRuntimeOnly(libs.bundles.domain.testRuntimeOnly)
    mockitoAgent(libs.org.mockito.mockito.core)
}

gradle.sharedServices.registerIfAbsent("databaseService", DatabaseService::class.java) {}

val generateJooq = tasks.register("generateJooq", CodegenTask::class) {
    description = "Generates JOOQ code"
}

sourceSets {
    main {
        java {
            srcDir(generateJooq.flatMap { it.outputDirectory })
        }
    }
}

class JavaAgentArgs(@get:Classpath val agent: FileCollection) : CommandLineArgumentProvider {

    override fun asArguments() =
        listOf("-javaagent:${agent.asPath}", "-Xshare:off")

}

tasks {
    test {
        jvmArgumentProviders.add(JavaAgentArgs(mockitoAgent))
        testLogging {
            events("passed", "skipped", "failed")
        }
        systemProperty("spring.profiles.active", "test")
    }
    jacocoTestReport {
        classDirectories.setFrom(sourceSets.main.get().output.asFileTree.matching {
            exclude("io/github/pgatzka/helios/jooq/**")
        })
    }
}