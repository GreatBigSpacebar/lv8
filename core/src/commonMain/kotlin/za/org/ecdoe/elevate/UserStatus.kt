package za.org.ecdoe.elevate

import kotlinx.serialization.Serializable

/**
 * Represents the account lifecycle and sign-in status of a user.
 *
 * Controls whether an account is permitted to authenticate, temporarily restricted, archived, or soft-deleted.
 *
 * Example:
 * ```kotlin
 * if (status == UserStatus.Active) {
 *     // Authenticate user
 * }
 * ```
 */
@Serializable
enum class UserStatus {
    /** Account is active and user sign-in is allowed. */
    Active,

    /** Account is locked, blocking sign-in. */
    Locked,

    /** Account is temporarily suspended from logging in. */
    Suspended,

    /** Account is archived; sign-in is allowed solely for recovery until expiration. */
    Archived,

    /** Account is queued for permanent deletion. */
    Deleted;
}
