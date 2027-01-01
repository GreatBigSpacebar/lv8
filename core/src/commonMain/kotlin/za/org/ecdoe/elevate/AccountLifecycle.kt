package za.org.ecdoe.elevate

import kotlinx.serialization.Serializable

/** Explicit verification status for SACE and PERSAL identifiers. */
@Serializable
enum class VerificationStatus {
    Unverified,
    Pending,
    Verified,
}

/** Allowed state transitions for account lifecycle management. */
object AccountLifecycle {
    private val transitions: Map<UserStatus, Set<UserStatus>> = mapOf(
        UserStatus.Active to setOf(UserStatus.Locked, UserStatus.Suspended, UserStatus.Archived),
        UserStatus.Locked to setOf(UserStatus.Active, UserStatus.Suspended, UserStatus.Archived),
        UserStatus.Suspended to setOf(UserStatus.Active, UserStatus.Locked, UserStatus.Archived),
        UserStatus.Archived to setOf(UserStatus.Active, UserStatus.Deleted),
        UserStatus.Deleted to setOf(UserStatus.Archived),
    )

    fun canTransition(from: UserStatus, to: UserStatus): Boolean =
        from == to || (transitions[from]?.contains(to) == true)

    fun allowedTargets(from: UserStatus): Set<UserStatus> =
        transitions[from].orEmpty()
}
