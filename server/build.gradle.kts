plugins {
    alias(libs.plugins.kotlinJvm)
    alias(libs.plugins.ktor)
    alias(libs.plugins.koin.compiler)
    alias(libs.plugins.kotlin.serialization)
}

group = "za.org.ecdoe.elevate"
version = "1.0.0"
application {
    mainClass = "za.org.ecdoe.elevate.ApplicationKt"
}

dependencies {
    api(project(":core"))
    implementation(libs.ktor.serverCore)
    implementation(libs.ktor.serverNetty)
    implementation(libs.ktor.server.cors)
    implementation(libs.ktor.server.statusPages)
    testImplementation(libs.ktor.serverTestHost)
    testImplementation(libs.kotlin.testJunit)
    api(libs.ktor.server.auth)
    api(libs.ktor.server.auth.jwt)
    implementation(libs.ktor.server.contentNegotiation)
    implementation(libs.ktor.server.serialization.json)
    implementation(libs.argon2.jvm)
    implementation(libs.koin.core)
    implementation(libs.koin.ktor)
    implementation(libs.koin.logger.slf4j)
    testImplementation(libs.koin.test)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.logback)
    implementation(jetbrainsExposed.core)
    implementation(jetbrainsExposed.dao)
    implementation(jetbrainsExposed.jdbc)
    implementation(libs.postgresql)
    implementation(libs.hikariCP)
    implementation(libs.flyway.core)
    implementation(libs.flyway.postgresql)
    testImplementation(libs.kotlin.test)
    testImplementation(libs.kotlinx.coroutines.test)
}

kotlin {
    compilerOptions {
        freeCompilerArgs.add("-opt-in=kotlin.uuid.ExperimentalUuidApi")
    }
}

koinCompiler {
    userLogs = true
    debugLogs = false
    unsafeDslChecks = false
}
