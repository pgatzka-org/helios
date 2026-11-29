plugins {
    alias(libs.plugins.org.sonarqube)
}

sonar {
    properties {
        property("sonar.projectKey", "io.github.pgatzka:helios")
        property("sonar.organization", "pgatzka-org")
    }
}