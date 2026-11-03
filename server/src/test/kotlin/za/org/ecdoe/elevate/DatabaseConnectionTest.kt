package za.org.ecdoe.elevate

import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.koin.core.context.GlobalContext.startKoin
import org.koin.core.context.stopKoin
import org.koin.test.KoinTest
import org.koin.test.get
import za.org.ecdoe.elevate.data.schema.SchemaEnvironment
import za.org.ecdoe.elevate.di.applicationModule
import za.org.ecdoe.elevate.di.dataModule
import za.org.ecdoe.elevate.di.securityModule
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class DatabaseConnectionTest : KoinTest {
    @BeforeTest
    fun setUp() {
        startKoin {
            modules(securityModule(), dataModule(), applicationModule())
        }
    }

    @Test
    fun `can get connection pool config`() {
        val cpCfg = get<HikariConfig>()
        assertNotNull(cpCfg.jdbcUrl)
    }

    @Test
    fun `can get connection pool data source`() {
        val ds = get<HikariDataSource>()
        assertNotNull(ds.connection)
    }

    @Test
    fun `DB has the right URL`() {
        val db = get<Database>()
        val expectedURL = SchemaEnvironment.DB_URL
        assertEquals(expectedURL, db.url)
    }

    @Test
    fun `can connect and execute simple query`() {
        val db = get<Database>()
        transaction(db) {
            exec("SELECT 1;") { rs ->
                assert(rs.next())
                assertEquals(1, rs.getInt(1))
            }
        }
    }

    @Test
    fun `can connect and check database version`() {
        val db = get<Database>()
        transaction(db) {
            exec("SELECT version();") { rs ->
                assert(rs.next())
                val version = rs.getString(1)
                assert(version.contains("PostgreSQL", ignoreCase = true))
            }
        }
    }

    @AfterTest
    fun tearDown() {
        stopKoin()
    }
}