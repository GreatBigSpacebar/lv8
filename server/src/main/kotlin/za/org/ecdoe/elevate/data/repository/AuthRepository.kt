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

/**
 * Data repository interface managing user authentication and account
 * credentials.
 *
 * Provides operations for querying password hashes, updating password
 * credentials, and managing user account lifecycle statuses (e.g., Active,
 * Suspended).
 *
 * Operations can be executed individually or grouped within a single
 * atomic database transaction using [execute].
 *
 * ### Example Usage
 *
 * ```kotlin
 * val authRepository: AuthRepository = ExposedAuthRepository(database)
 *
 * // Single read operation (auto-encapsulated in a transaction)
 * val storedHash = authRepository.getPasswordHash(Email("user@example.com"))
 *
 * // Transactional block grouping multiple operations under a single database transaction
 * authRepository.execute {
 *     updatePasswordHash(userId, newHashedPassword)
 *     setAccountStatus(userId, UserStatus.Active)
 * }
 * ```
 *
 * @see ExposedAuthRepository
 */
interface AuthRepository {

    /**
     * Retrieves the stored password hash string for a user identified by their
     * [UserId].
     *
     * @param id The unique [UserId] of the target user account.
     * @return The stored password hash string, or `null` if no matching
     *    account is found.
     */
    suspend fun getPasswordHash(id: UserId): String?

    /**
     * Retrieves the stored password hash string for a user identified by their
     * username.
     *
     * @param username The unique username string of the target user account.
     * @return The stored password hash string, or `null` if no matching
     *    account is found.
     */
    suspend fun getPasswordHash(username: String): String?

    /**
     * Retrieves the stored password hash string for a user identified by their
     * [Email].
     *
     * @param email The [Email] value object of the target user account.
     * @return The stored password hash string, or `null` if no matching
     *    account is found.
     */
    suspend fun getPasswordHash(email: Email): String?

    /**
     * Retrieves the current account status for a user identified by their
     * [UserId].
     *
     * @param id The unique [UserId] of the target user account.
     * @return The current [UserStatus] lifecycle state, or `null` if no
     *    account is found.
     */
    suspend fun getAccountStatus(id: UserId): UserStatus?

    /**
     * Updates the password hash string for a user account and updates the last
     * modified timestamp.
     *
     * @param id The unique [UserId] of the target user account.
     * @param hash The new securely hashed password string to persist.
     */
    suspend fun updatePasswordHash(id: UserId, hash: String)

    /**
     * Updates the lifecycle status of a user account and updates the last
     * modified timestamp.
     *
     * @param id The unique [UserId] of the target user account.
     * @param status The new [UserStatus] lifecycle state (e.g.,
     *    [UserStatus.Active], [UserStatus.Suspended]).
     */
    suspend fun setAccountStatus(id: UserId, status: UserStatus)

    /**
     * Executes a transactional unit of work. All repository operations called
     * within [block] share a single database transaction context.
     *
     * @param R The return type of [block].
     * @param block The transactional scope executing repository methods.
     * @return The result returned by [block].
     */
    suspend fun <R> execute(block: suspend AuthRepository.() -> R): R

}

/**
 * Exposed ORM implementation of [AuthRepository] backed by a JetBrains
 * Exposed [Database].
 *
 * Executes queries and updates against the [UserAccounts] database table
 * using Exposed transactions.
 *
 * @property db The JetBrains Exposed [Database] connection instance used
 *    to perform SQL transactions.
 *
 * ### Example Usage
 *
 * ```kotlin
 * val db = Database.connect("jdbc:h2:mem:test", driver = "org.h2.Driver")
 * val repository: AuthRepository = ExposedAuthRepository(db)
 * ```
 *
 * @see AuthRepository
 * @see UserAccounts
 */
class ExposedAuthRepository(private val db: Database) : AuthRepository {

    /**
     * Retrieves the stored password hash string for a user by [UserId].
     *
     * Query matches against [UserAccounts.id].
     *
     * @param id The [UserId] of the user account.
     * @return The password hash string, or `null` if no account is found.
     */
    override suspend fun getPasswordHash(id: UserId): String? = transaction(db) {
        UserAccounts.selectAll().where { UserAccounts.id eq id.value }.singleOrNull()
            ?.get(UserAccounts.hash)
    }

    /**
     * Retrieves the stored password hash string for a user by username.
     *
     * Query matches against [UserAccounts.username].
     *
     * @param username The unique username string of the user account.
     * @return The password hash string, or `null` if no account is found.
     */
    override suspend fun getPasswordHash(username: String): String? = transaction(db) {
        UserAccounts.selectAll().where { UserAccounts.username eq username }.singleOrNull()
            ?.get(UserAccounts.hash)
    }

    /**
     * Retrieves the stored password hash string for a user by [Email].
     *
     * Query matches against [UserAccounts.email].
     *
     * @param email The [Email] of the user account.
     * @return The password hash string, or `null` if no account is found.
     */
    override suspend fun getPasswordHash(email: Email): String? = transaction(db) {
        UserAccounts.selectAll().where { UserAccounts.email eq email.value }.singleOrNull()
            ?.get(UserAccounts.hash)
    }

    /**
     * Updates the password hash string for a user identified by [UserId].
     *
     * Also updates [UserAccounts.ts_updated] to the current system epoch
     * timestamp in seconds.
     *
     * @param id The [UserId] of the user account.
     * @param hash The new password hash string.
     */
    override suspend fun updatePasswordHash(id: UserId, hash: String): Unit = transaction(db) {
        val now = Clock.System.now().epochSeconds
        UserAccounts.update(where = { UserAccounts.id eq id.value }) { statement ->
            statement[UserAccounts.hash] = hash
            statement[UserAccounts.ts_updated] = now
        }
    }

    /**
     * Updates the account status for a user identified by [UserId].
     *
     * Also updates [UserAccounts.ts_updated] to the current system epoch
     * timestamp in seconds.
     *
     * @param id The [UserId] of the user account.
     * @param status The new [UserStatus] to apply.
     */
    override suspend fun setAccountStatus(id: UserId, status: UserStatus): Unit = transaction(db) {
        val now = Clock.System.now().epochSeconds
        UserAccounts.update(where = { UserAccounts.id eq id.value }) { statement ->
            statement[UserAccounts.status] = status
            statement[UserAccounts.ts_updated] = now
        }
    }

    /**
     * Retrieves the account status for a user identified by [UserId].
     *
     * Query matches against [UserAccounts.id].
     *
     * @param id The [UserId] of the user account.
     * @return The [UserStatus] of the account, or `null` if no account is
     *    found.
     */
    override suspend fun getAccountStatus(id: UserId): UserStatus? = transaction(db) {
        UserAccounts.selectAll().where { UserAccounts.id eq id.value }.singleOrNull()?.get(
            UserAccounts.status
        )
    }

    /**
     * Executes [block] inside a single database transaction context on [db].
     *
     * Any repository function called within [block] automatically reuses the
     * active Exposed transaction.
     *
     * @param R The return type of [block].
     * @param block The transactional scope unit of work.
     * @return The result returned by [block].
     */
    override suspend fun <R> execute(block: suspend AuthRepository.() -> R): R = transaction(db) {
        SchemaUtils.setSchema(SchemaEnvironment.SCHEMA)
        runBlocking {
            this@ExposedAuthRepository.block()
        }
    }
}
