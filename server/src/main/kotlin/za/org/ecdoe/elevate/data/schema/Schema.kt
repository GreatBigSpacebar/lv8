package za.org.ecdoe.elevate.data.schema

import org.jetbrains.exposed.v1.core.Schema

object SchemaEnvironment {
    private const val PGSQL_DRIVER = "org.postgresql.Driver"
    const val DRIVER = PGSQL_DRIVER

    val DB_URL: String? = System.getenv("PGSQL_URL")?.takeIf { it.isNotBlank() }
    val USERNAME: String = System.getenv("PGSQL_USR")?.takeIf { it.isNotBlank() } ?: "elevate_server"
    val PASSWORD: String? = System.getenv("PGSQL_PW")?.takeIf { it.isNotBlank() }
    val SCHEMA_OWNR: String = System.getenv("SCHEMA_OWNR")?.takeIf { it.isNotBlank() } ?: USERNAME
    val SCHEMA_NAME: String = System.getenv("SCHEMA_NAME")?.takeIf { it.isNotBlank() } ?: "elevate"

    /** Explicit opt-in required for zero-config in-memory demo mode. */
    val isDemoMode: Boolean
        get() = System.getenv("ELEVATE_DEMO_MODE")?.equals("true", ignoreCase = true) == true

    /** True when both PGSQL_URL and PGSQL_PW are supplied via environment variables. */
    val isPostgresConfigured: Boolean
        get() = DB_URL != null && PASSWORD != null

    val SCHEMA = Schema(
        name = SCHEMA_NAME,
        authorization = SCHEMA_OWNR,
    )
}
