package za.org.ecdoe.elevate.di

import com.zaxxer.hikari.HikariDataSource
import org.jetbrains.exposed.v1.jdbc.Database
import org.koin.dsl.module
import org.slf4j.LoggerFactory
import za.org.ecdoe.elevate.data.config.DataSourceConfig
import za.org.ecdoe.elevate.data.repository.AuthRepository
import za.org.ecdoe.elevate.data.repository.DomainEventRepository
import za.org.ecdoe.elevate.data.repository.ElevatePlatformStore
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
    when {
        SchemaEnvironment.isPostgresConfigured -> {
            logger.info("Starting Elevate server in PostgreSQL mode (${SchemaEnvironment.DB_URL}, schema=${SchemaEnvironment.SCHEMA_NAME}).")
            single<HikariDataSource> { DataSourceConfig.createDataSource() }
            single<Database> { DataSourceConfig.connectAndMigrate(get()) }
            single<UserRepository> { ExposedUserRepository(get()) }
            single<AuthRepository> { ExposedAuthRepository(get()) }
            single<PortfolioRepository> { ExposedPortfolioRepository(get()) }
            single<DomainEventRepository> { ExposedDomainEventRepository(get()) }
            single<ElevatePlatformStore> { ElevatePlatformStore() }
        }
        SchemaEnvironment.isDemoMode -> {
            logger.warn(
                "ELEVATE_DEMO_MODE=true detected. Starting Elevate server in IN-MEMORY DEMO mode with seeded ECDOE accounts. Never enable this flag in production.",
            )
            single<InMemoryElevateStore> { InMemoryElevateStore(get<PasswordHashProvider>()) }
            single<ElevatePlatformStore> {
                val inMem = get<InMemoryElevateStore>()
                ElevatePlatformStore().also { it.seedDemoRelationships(inMem.demoUsersByUsername) }
            }
            single<UserRepository> { InMemoryUserRepository(get()) }
            single<AuthRepository> { InMemoryAuthRepository(get()) }
            single<PortfolioRepository> { InMemoryPortfolioRepository(get()) }
            single<DomainEventRepository> { InMemoryDomainEventRepository(get()) }
        }
        else -> {
            throw IllegalStateException(
                "PostgreSQL is not configured (set PGSQL_URL and PGSQL_PW) and ELEVATE_DEMO_MODE is not set to 'true'. Refusing to start with a silent in-memory fallback.",
            )
        }
    }
}
