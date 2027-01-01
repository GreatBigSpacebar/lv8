plugins {
    alias(libs.plugins.androidApplication) apply false
    alias(libs.plugins.androidMultiplatformLibrary) apply false
    alias(libs.plugins.composeMultiplatform) apply false
    alias(libs.plugins.composeCompiler) apply false
    alias(libs.plugins.kotlinJvm) apply false
    alias(libs.plugins.kotlinMultiplatform) apply false
    alias(libs.plugins.ktor) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.androidx.room3) apply false
    alias(libs.plugins.koin.compiler) apply false
}

tasks.register("generateLibraryManifest") {
    group = "documentation"
    description = "Generates a manifest of all libraries used across all modules."

    doLast {
        val manifestFile = File(rootDir, "LIBRARY_MANIFEST.md")
        val sb = StringBuilder()
        sb.append("# Project Library Manifest\n\n")
        sb.append("Generated on: ${java.time.LocalDateTime.now()}\n\n")

        subprojects {
            val moduleName = this.name
            sb.append("## Module: :$moduleName\n")

            val dependenciesList = mutableSetOf<String>()
            configurations.forEach { config ->
                config.dependencies.forEach { dep ->
                    if (dep.group != null) {
                        dependenciesList.add("- ${dep.group}:${dep.name}:${dep.version ?: "unspecified"}")
                    }
                }
            }

            if (dependenciesList.isEmpty()) {
                sb.append("*No external library dependencies.*\n\n")
            } else {
                dependenciesList.sorted().forEach { sb.append("$it\n") }
                sb.append("\n")
            }
        }

        manifestFile.writeText(sb.toString())
        logger.lifecycle("Library manifest successfully updated at: ${manifestFile.absolutePath}")
    }
}
