package za.org.ecdoe.elevate.di

import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import org.jetbrains.exposed.v1.jdbc.Database
import org.koin.core.qualifier.named
import org.koin.core.scope.Scope
import org.koin.dsl.module
import za.org.ecdoe.elevate.data.config.CpConfig
import za.org.ecdoe.elevate.data.repository.AuthRepository
import za.org.ecdoe.elevate.data.repository.ExposedAuthRepository
import za.org.ecdoe.elevate.data.repository.ExposedUserRepository
import za.org.ecdoe.elevate.data.repository.UserRepository
import za.org.ecdoe.elevate.data.schema.SchemaEnvironment


private const val SERVER_DATA_MODULE_NAME = "KoinDI@Elevate:server:data"

fun dataModule() = module {

    named(SERVER_DATA_MODULE_NAME)

    single<HikariConfig>(
        createdAtStart = true,
    ) {
        HikariConfig().apply {
//    PostgreSQL JDBC settings
            jdbcUrl = SchemaEnvironment.DB_URL
            driverClassName = SchemaEnvironment.DRIVER
            username = SchemaEnvironment.USERNAME
            password = SchemaEnvironment.PASSWORD
//    Pool Tuning
            maximumPoolSize = CpConfig.CONNECTION_POOL_MAXIMUM_CONNECTIONS
            minimumIdle = CpConfig.CONNECTION_POOL_MIN_IDLE_CONNECTIONS
            idleTimeout = CpConfig.CONNECTION_POOL_IDLE_TIMEOUT
            connectionTimeout = CpConfig.CONNECTION_POOL_CONNECTION_TIMEOUT
            isAutoCommit = CpConfig.AUTO_COMMIT_PREFERENCE
//    PGSQL-specific driver optimizations
            addDataSourceProperty("cachePrepStmts", "true")
            addDataSourceProperty("prepStmtCacheSize", "250")
            addDataSourceProperty("prepStmtCacheSqlLimit", "2048")
            
        }

    }

    single<HikariDataSource> {
        HikariDataSource(HikariConfig)
    }

    single<Database>(createdAtStart = true) {
        Database.connect(HikariDataSource)
    }

    single<UserRepository>(createdAtStart = true) {
        ExposedUserRepository(ExposedDatabase)
    }

    single<AuthRepository>(createdAtStart = true) {
        ExposedAuthRepository(ExposedDatabase)
    }

}


val Scope.HikariConfig: HikariConfig
    get() = get<HikariConfig>()
val Scope.HikariDataSource: HikariDataSource
    get() = get<HikariDataSource>()
val Scope.ExposedDatabase: Database
    get() = get<Database>()
