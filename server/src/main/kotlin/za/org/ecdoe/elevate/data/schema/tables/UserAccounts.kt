package za.org.ecdoe.elevate.data.schema.tables

import org.jetbrains.exposed.v1.core.dao.id.UuidTable
import za.org.ecdoe.elevate.UserStatus
import kotlin.time.Clock

/**
 * Exposed table schema mapping user authentication and account metadata in the database.
 *
 * Manages unique account credentials (email, username), password hash, account status,
 * creation and modification timestamps, and password reset flags.
 *
 * Example usage with Exposed:
 * ```kotlin
 * val account = UserAccounts.selectAll()
 *     .where { UserAccounts.email eq "user@example.com" }
 *     .singleOrNull()
 * ```
 */
object UserAccounts : UuidTable("user_accounts") {
    /** Unique email address of the account (max 254 characters). */
    val email = varchar(Columns.EMAIL, 254).uniqueIndex()

    /** Unique username for authentication or profile identification (max 64 characters). */
    val username = varchar(Columns.USERNAME, 64).uniqueIndex()

    /** Securely hashed password string (max 255 characters). */
    val hash = varchar(Columns.HASH, 255)

    /** Account access lifecycle state, defaulting to [UserStatus.Active]. */
    val status = enumeration(Columns.STATUS, UserStatus::class).default(UserStatus.Active)

    /** Account creation timestamp in epoch seconds. Defaults to current system time. */
    val ts_created = long(Columns.TS_CREATED).clientDefault { Clock.System.now().epochSeconds }

    /** Account last updated timestamp in epoch seconds. Defaults to current system time. */
    val ts_updated = long(Columns.TS_UPDATED).clientDefault { Clock.System.now().epochSeconds }

    /** Flag indicating whether the user must update their password on next sign in. Defaults to `false`. */
    val update_password = bool(Columns.UPDATE_PASSWORD).default(false)

    /** Column name constants for the `user_accounts` database table. */
    internal object Columns {
        const val ID = "id"
        const val EMAIL = "email"
        const val USERNAME = "username"
        const val HASH = "hash"
        const val STATUS = "status"
        const val TS_CREATED = "ts_created"
        const val TS_UPDATED = "ts_updated"
        const val UPDATE_PASSWORD = "update_password"
    }
}
