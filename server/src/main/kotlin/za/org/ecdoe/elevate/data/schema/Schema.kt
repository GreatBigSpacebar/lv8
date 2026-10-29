package za.org.ecdoe.elevate.data.schema

import org.jetbrains.exposed.v1.core.Schema

object SchemaEnvironment {

    private const val PGSQL_DRIVER = "org.postgresql.Driver"
    const val DRIVER = PGSQL_DRIVER
    val USERNAME = System.getenv("PGSQL_USR") ?: "elevate_server"
    val PASSWORD = System.getenv("PGSQL_PW") ?: "password"
    val DB_URL = System.getenv("PGSQL_URL") ?: "jdbc:postgresql://localhost:5432/elevate"
    val SCHEMA_OWNR = System.getenv("SCHEMA_OWNR") ?: USERNAME
    val SCHEMA_NAME = System.getenv("SCHEMA_NAME") ?: "dev"
    val SCHEMA = Schema(
        name = SCHEMA_NAME,
        authorization = SCHEMA_OWNR,
        password = PASSWORD,
    )
}