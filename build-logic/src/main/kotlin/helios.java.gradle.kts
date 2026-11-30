plugins {
    id("java")
    id("jacoco")
    id("io.freefair.lombok")
    id("com.diffplug.spotless")
}

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(25))
    }
}

repositories {
    mavenCentral()
}

tasks {
    withType<JavaCompile> {
        options.encoding = "UTF-8"
        options.compilerArgs.add("-Xlint:all")
    }
    withType<Test> {
        useJUnitPlatform()
    }
    test {
        finalizedBy(jacocoTestReport)
    }
    jacocoTestReport {
        dependsOn(tasks.test)
        reports {
            xml.required = true
            html.required = true
        }
    }
}

spotless {
    java {
        targetExclude(fileTree(layout.buildDirectory) { include("**/*.java") })
        removeUnusedImports()
        palantirJavaFormat("2.103.0")
        formatAnnotations()
    }
}