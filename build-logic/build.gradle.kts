plugins {
    `kotlin-dsl`
}

repositories {
    mavenCentral()
}

dependencies {
    implementation(libs.io.freefair.lombok.io.freefair.lombok.gradle.plugin)
    implementation(libs.com.diffplug.spotless.com.diffplug.spotless.gradle.plugin)
}