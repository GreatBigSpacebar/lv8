import org.jetbrains.exposed.v1.plugin.core.migration.VersionFormat

plugins {
    alias(libs.plugins.kotlinJvm)
    alias(libs.plugins.ktor)
    alias(libs.plugins.koin.compiler)
    alias(libs.plugins.kotlin.serialization)
    id("org.jetbrains.exposed.plugin") version "1.5.0"
}

group = "za.org.ecdoe.elevate"
version = "1.0.0"
application {
    mainClass = "za.org.ecdoe.elevate.ApplicationKt"
}


exposed {
    migrations {
        tablesPackage.set("za.org.ecdoe.data.schema.tables")
        databaseUrl.set(System.getenv("PGSQL_URL"))
        databaseUser.set(System.getenv("PGSQL_USR"))
        databasePassword.set(System.getenv("PGSQL_PW"))

        classpath = sourceSets.main.get().runtimeClasspath
        fileDirectory.set(layout.projectDirectory.dir("src/main/res/db/migrations"))
        filePrefix.set("V")
        fileVersionFormat.set(VersionFormat.MAJOR_MINOR)
        fileSeparator.set("__")
        useUpperCaseDescription.set(true)
        fileExtension.set(".sql")
    }
}

dependencies {
    api(project(":core"))
//    --- Core ---
    implementation(libs.ktor.serverCore)
    implementation(libs.ktor.serverNetty)
    testImplementation(libs.ktor.serverTestHost)
    testImplementation(libs.kotlin.testJunit)
//    --- Default ---
    api(libs.ktor.server.auth)
    api(libs.ktor.server.auth.jwt)
//    --- Ktor Auth Plugin ---
    implementation(libs.ktor.server.contentNegotiation)
    implementation(libs.ktor.server.serialization.json)
//    --- Ktor Content Negotiation Plugin & Serialization ---
    implementation(libs.argon2.jvm)
//    --- Argon2 ---
    implementation(libs.koin.core)
    implementation(libs.koin.ktor)
    implementation(libs.koin.logger.slf4j)
    testImplementation(libs.koin.test)
//    --- Koin ---
    implementation(libs.kotlinx.coroutines.core)
//    --- Coroutines ---

    implementation(libs.logback)
//    --- Logback
    implementation(jetbrainsExposed.core)
    implementation(jetbrainsExposed.dao)
    implementation(jetbrainsExposed.jdbc)
    implementation(libs.postgresql)
    implementation(libs.hikariCP)
    testImplementation(libs.kotlin.test)
//    --- Exposed ---
}

tasks.named("build") {
    dependsOn("generateMigrations")
}