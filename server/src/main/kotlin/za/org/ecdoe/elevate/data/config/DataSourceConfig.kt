package za.org.ecdoe.elevate.data.config

import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.SchemaUtils
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import za.org.ecdoe.elevate.data.schema.SchemaEnvironment
import za.org.ecdoe.elevate.data.schema.tables.DomainEvents
import za.org.ecdoe.elevate.data.schema.tables.UserAccounts
import za.org.ecdoe.elevate.data.schema.tables.UserPortfolios
import za.org.ecdoe.elevate.data.schema.tables.UserProfiles

object DataSourceConfig {
    fun createDataSource(): HikariDataSource {
        val jdbcUrl = requireNotNull(SchemaEnvironment.DB_URL) {
            "PGSQL_URL must be set when running in PostgreSQL mode."
        }
        val dbPassword = requireNotNull(SchemaEnvironment.PASSWORD) {
            "PGSQL_PW must be set when running in PostgreSQL mode."
        }

        val config = HikariConfig().apply {
            driverClassName = SchemaEnvironment.DRIVER
            this.jdbcUrl = jdbcUrl
            username = SchemaEnvironment.USERNAME
            password = dbPassword
            maximumPoolSize = (System.getenv("PGSQL_POOL_SIZE")?.toIntOrNull() ?: 10)
            isAutoCommit = false
            transactionIsolation = "TRANSACTION_REPEATABLE_READ"
            validate()
        }
        return HikariDataSource(config)
    }

    fun connectAndMigrate(dataSource: HikariDataSource): Database {
        val db = Database.connect(dataSource)
        transaction(db) {
            SchemaUtils.createSchema(SchemaEnvironment.SCHEMA)
            SchemaUtils.setSchema(SchemaEnvironment.SCHEMA)
            SchemaUtils.createMissingTablesAndColumns(
                UserAccounts,
                UserProfiles,
                UserPortfolios,
                DomainEvents,
            )
        }
        return db
    }
}
