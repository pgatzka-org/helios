plugins {
    id("helios.java") apply false
    alias(libs.plugins.org.sonarqube)
}

sonar {
    properties {
        property("sonar.projectKey", "io.github.pgatzka:helios")
        property("sonar.organization", "pgatzka-org")
        property("sonar.coverage.exclusions", "**/io/github/pgatzka/helios/jooq/**")
    }
}