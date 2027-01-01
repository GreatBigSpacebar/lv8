package za.org.ecdoe.elevate.data.repository

import kotlinx.coroutines.runBlocking
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.SchemaUtils
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.jdbc.update
import za.org.ecdoe.elevate.UserStatus
import za.org.ecdoe.elevate.data.schema.SchemaEnvironment
import za.org.ecdoe.elevate.data.schema.tables.UserAccounts
import za.org.ecdoe.elevate.value.Email
import za.org.ecdoe.elevate.value.UserId
import kotlin.time.Clock

interface AuthRepository {
    suspend fun getPasswordHash(id: UserId): String?
    suspend fun getPasswordHash(username: String): String?
    suspend fun getPasswordHash(email: Email): String?
    suspend fun getAccountStatus(id: UserId): UserStatus?
    suspend fun isPasswordUpdateRequired(id: UserId): Boolean
    suspend fun updatePasswordHash(id: UserId, hash: String, clearResetFlag: Boolean = true)
    suspend fun setAccountStatus(id: UserId, status: UserStatus)
    suspend fun <R> execute(block: suspend AuthRepository.() -> R): R
}

class ExposedAuthRepository(private val db: Database) : AuthRepository {

    override suspend fun getPasswordHash(id: UserId): String? = transaction(db) {
        UserAccounts.selectAll().where { UserAccounts.id eq id.value }.singleOrNull()
            ?.get(UserAccounts.hash)
    }

    override suspend fun getPasswordHash(username: String): String? = transaction(db) {
        UserAccounts.selectAll().where { UserAccounts.username eq username }.singleOrNull()
            ?.get(UserAccounts.hash)
    }

    override suspend fun getPasswordHash(email: Email): String? = transaction(db) {
        UserAccounts.selectAll().where { UserAccounts.email eq email.value }.singleOrNull()
            ?.get(UserAccounts.hash)
    }

    override suspend fun getAccountStatus(id: UserId): UserStatus? = transaction(db) {
        UserAccounts.selectAll().where { UserAccounts.id eq id.value }.singleOrNull()
            ?.get(UserAccounts.status)
    }

    override suspend fun isPasswordUpdateRequired(id: UserId): Boolean = transaction(db) {
        UserAccounts.selectAll().where { UserAccounts.id eq id.value }.singleOrNull()
            ?.get(UserAccounts.update_password) ?: false
    }

    override suspend fun updatePasswordHash(id: UserId, hash: String, clearResetFlag: Boolean): Unit =
        transaction(db) {
            val now = Clock.System.now().epochSeconds
            UserAccounts.update(where = { UserAccounts.id eq id.value }) { statement ->
                statement[UserAccounts.hash] = hash
                if (clearResetFlag) statement[UserAccounts.update_password] = false
                statement[UserAccounts.ts_updated] = now
            }
        }

    override suspend fun setAccountStatus(id: UserId, status: UserStatus): Unit = transaction(db) {
        val now = Clock.System.now().epochSeconds
        UserAccounts.update(where = { UserAccounts.id eq id.value }) { statement ->
            statement[UserAccounts.status] = status
            statement[UserAccounts.ts_updated] = now
        }
    }

    override suspend fun <R> execute(block: suspend AuthRepository.() -> R): R = transaction(db) {
        SchemaUtils.setSchema(SchemaEnvironment.SCHEMA)
        runBlocking {
            this@ExposedAuthRepository.block()
        }
    }
}
