package za.org.ecdoe.elevate.di

import com.zaxxer.hikari.HikariDataSource
import org.jetbrains.exposed.v1.jdbc.Database
import org.koin.dsl.module
import org.slf4j.LoggerFactory
import za.org.ecdoe.elevate.data.config.DataSourceConfig
import za.org.ecdoe.elevate.data.repository.AuthRepository
import za.org.ecdoe.elevate.data.repository.DomainEventRepository
import za.org.ecdoe.elevate.data.repository.ExposedAuthRepository
import za.org.ecdoe.elevate.data.repository.ExposedDomainEventRepository
import za.org.ecdoe.elevate.data.repository.ExposedPortfolioRepository
import za.org.ecdoe.elevate.data.repository.ExposedUserRepository
import za.org.ecdoe.elevate.data.repository.InMemoryAuthRepository
import za.org.ecdoe.elevate.data.repository.InMemoryDomainEventRepository
import za.org.ecdoe.elevate.data.repository.InMemoryElevateStore
import za.org.ecdoe.elevate.data.repository.InMemoryPortfolioRepository
import za.org.ecdoe.elevate.data.repository.InMemoryUserRepository
import za.org.ecdoe.elevate.data.repository.PortfolioRepository
import za.org.ecdoe.elevate.data.repository.UserRepository
import za.org.ecdoe.elevate.data.schema.SchemaEnvironment
import za.org.ecdoe.elevate.security.auth.password.PasswordHashProvider

private val logger = LoggerFactory.getLogger("DataModule")

fun dataModule() = module {
    if (SchemaEnvironment.isPostgresConfigured) {
        logger.info("Starting Elevate server in PostgreSQL mode (${SchemaEnvironment.DB_URL}).")
        single<HikariDataSource> { DataSourceConfig.createDataSource() }
        single<Database> { DataSourceConfig.connectAndMigrate(get()) }
        single<UserRepository> { ExposedUserRepository(get()) }
        single<AuthRepository> { ExposedAuthRepository(get()) }
        single<PortfolioRepository> { ExposedPortfolioRepository(get()) }
        single<DomainEventRepository> { ExposedDomainEventRepository(get()) }
    } else {
        logger.warn(
            "PGSQL_URL / PGSQL_PW not set. Starting Elevate server in ZERO-CONFIG IN-MEMORY mode with seeded ECDOE demo accounts (sdlamini, nmokoena, tndlovu, pnaidoo, padams). Data resets on restart. Set PGSQL_URL and PGSQL_PW to use PostgreSQL.",
        )
        single<InMemoryElevateStore> { InMemoryElevateStore(get<PasswordHashProvider>()) }
        single<UserRepository> { InMemoryUserRepository(get()) }
        single<AuthRepository> { InMemoryAuthRepository(get()) }
        single<PortfolioRepository> { InMemoryPortfolioRepository(get()) }
        single<DomainEventRepository> { InMemoryDomainEventRepository(get()) }
    }
}
