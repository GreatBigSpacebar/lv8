package za.org.ecdoe.elevate.data.config

import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import org.flywaydb.core.Flyway
import org.jetbrains.exposed.v1.jdbc.Database
import za.org.ecdoe.elevate.data.schema.SchemaEnvironment

object DataSourceConfig {
    private val SAFE_SCHEMA_REGEX = Regex("^[a-zA-Z_][a-zA-Z0-9_]*$")

    fun createDataSource(): HikariDataSource {
        val jdbcUrl = requireNotNull(SchemaEnvironment.DB_URL) {
            "PGSQL_URL must be set when running in PostgreSQL mode."
        }
        val dbPassword = requireNotNull(SchemaEnvironment.PASSWORD) {
            "PGSQL_PW must be set when running in PostgreSQL mode."
        }
        val safeSchema = SchemaEnvironment.SCHEMA_NAME.also {
            require(SAFE_SCHEMA_REGEX.matches(it)) {
                "Invalid SCHEMA_NAME '$it'. Use alphanumeric characters and underscores only."
            }
        }

        val config = HikariConfig().apply {
            driverClassName = SchemaEnvironment.DRIVER
            this.jdbcUrl = jdbcUrl
            username = SchemaEnvironment.USERNAME
            password = dbPassword
            maximumPoolSize = System.getenv("PGSQL_POOL_SIZE")?.toIntOrNull() ?: 10
            isAutoCommit = false
            transactionIsolation = "TRANSACTION_REPEATABLE_READ"
            // Apply schema search_path on every pooled connection
            connectionInitSql = "SET search_path TO \"$safeSchema\""
            validate()
        }
        return HikariDataSource(config)
    }

    /**
     * Runs versioned Flyway SQL migrations instead of automatic table creation.
     */
    fun connectAndMigrate(dataSource: HikariDataSource): Database {
        Flyway.configure()
            .dataSource(dataSource)
            .schemas(SchemaEnvironment.SCHEMA_NAME)
            .defaultSchema(SchemaEnvironment.SCHEMA_NAME)
            .createSchemas(true)
            .locations("classpath:db/migration")
            .load()
            .migrate()

        return Database.connect(dataSource)
    }
}
