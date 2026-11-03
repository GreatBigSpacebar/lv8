package za.org.ecdoe.elevate.aggregate

import kotlinx.serialization.Serializable
import za.org.ecdoe.elevate.Designation
import za.org.ecdoe.elevate.UserCredentials
import za.org.ecdoe.elevate.UserProfile
import za.org.ecdoe.elevate.UserStatus
import za.org.ecdoe.elevate.value.Contact
import za.org.ecdoe.elevate.value.Email
import za.org.ecdoe.elevate.value.Ethnicity
import za.org.ecdoe.elevate.value.Gender
import za.org.ecdoe.elevate.value.Jurisdiction
import za.org.ecdoe.elevate.value.UserId
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

/**
 * Represents the core User domain aggregate within the Elevate system.
 *
 * An aggregate root that binds together a user's identity ([UserId]),
 * account credentials ([UserCredentials]), personal & professional
 * profile details ([UserProfile]), and lifecycle status ([UserStatus]).
 *
 * ### Immutability & State Management
 * This aggregate is **immutable**. All mutation operations (such as
 * updating profile details, changing credentials, or updating account
 * status) return a **new instance** of [UserAggregate]. This pattern
 * ensures:
 * - Thread safety across coroutine boundaries.
 * - Reliable Jetpack Compose UI recomposition when stored in `StateFlow`
 *   or Compose `State` holders.
 * - Predictable state transitions without side effects.
 *
 * ### Usage Example
 *
 * ```kotlin
 * // Create a default user instance
 * val user = UserAggregate.default()
 *
 * // Update profile details immutably
 * val updatedUser = user.withUpdatedProfile(
 *     firstNames = listOf("Sipho", "John"),
 *     familyName = "Dlamini",
 *     designation = Designation.Educator.DOE
 * )
 *
 * // Check account status
 * if (updatedUser.isActive()) {
 *     println("User ${updatedUser.fullName} is active.")
 * }
 * ```
 *
 * @property id The unique identifier of the user (UUID v7).
 * @property credentials The account login credentials (username, primary
 *    email).
 * @property profile The personal, demographic, and professional profile
 *    details.
 * @property status The current lifecycle status of the account.
 */
@Serializable
data class UserAggregate @OptIn(ExperimentalUuidApi::class) constructor(
    val id: UserId,
    val credentials: UserCredentials,
    val profile: UserProfile,
    val status: UserStatus,
) {

    /**
     * Computed full display name combining [UserProfile.firstNames] and
     * [UserProfile.familyName].
     *
     * Filters out blank or empty entries and formats with space separation.
     *
     * Example:
     * - First names `["Sipho", "John"]`, Family name `"Dlamini"` -> `"Sipho
     *   John Dlamini"`
     */
    val fullName: String
        get() = (profile.firstNames.map { it.trim() } + profile.familyName)
            .filter { it.isNotBlank() }
            .joinToString(" ")

    /**
     * Primary display name for the user. Returns the first entry in
     * [UserProfile.firstNames], or falls back to [UserCredentials.username] if
     * empty or blank.
     *
     * Example:
     * - First names `["Sipho", "John"]` -> `"Sipho"`
     * - First names `[]`, Username `"sdlamini"` -> `"sdlamini"`
     */
    val firstName: String
        get() = profile.firstNames.firstOrNull()?.trim()?.ifBlank { null } ?: credentials.username

    /** Returns `true` if the account status is [UserStatus.Active]. */
    fun isActive(): Boolean = status == UserStatus.Active

    /**
     * Returns `true` if the account is locked due to security or failed login
     * attempts ([UserStatus.Locked]).
     */
    fun isLocked(): Boolean = status == UserStatus.Locked

    /**
     * Returns `true` if the account is temporarily suspended
     * ([UserStatus.Suspended]).
     */
    fun isSuspended(): Boolean = status == UserStatus.Suspended

    /** Returns `true` if the account has been archived ([UserStatus.Archived]). */
    fun isArchived(): Boolean = status == UserStatus.Archived

    /**
     * Returns `true` if the account is marked for deletion
     * ([UserStatus.Deleted]).
     */
    fun isDeleted(): Boolean = status == UserStatus.Deleted

    /**
     * Creates and returns a new copy of [UserAggregate] with updated profile
     * details.
     *
     * Any non-null parameter provided will replace the corresponding field in
     * the current [UserProfile]. Unspecified (null) parameters retain their
     * existing values.
     *
     * ### Example
     *
     * ```kotlin
     * val updatedUser = user.withUpdatedProfile(
     *     firstNames = listOf("Jane"),
     *     familyName = "Doe",
     *     saceNumber = "1234567"
     * )
     * ```
     *
     * @param firstNames Updated list of first names.
     * @param familyName Updated family/surname.
     * @param dateOfBirth Updated date of birth (epoch timestamp in
     *    milliseconds).
     * @param ethnicity Updated demographic ethnicity value.
     * @param gender Updated gender specification.
     * @param isDisabled Updated disability status flag.
     * @param designation Updated professional designation/role.
     * @param saceNumber Updated SACE (South African Council for Educators)
     *    registration number.
     * @param persalNumber Updated PERSAL government employee number.
     * @param jurisdiction Updated educational jurisdiction/district scope.
     * @param contactNumbers Updated list of contact phone numbers.
     * @param contactEmails Updated list of secondary contact emails.
     * @return A new [UserAggregate] instance containing the updated profile.
     */
    fun withUpdatedProfile(
        firstNames: List<String>? = null,
        familyName: String? = null,
        dateOfBirth: Long? = null,
        ethnicity: Ethnicity? = null,
        gender: Gender? = null,
        isDisabled: Boolean? = null,
        designation: Designation? = null,
        saceNumber: String? = null,
        persalNumber: String? = null,
        jurisdiction: Jurisdiction? = null,
        contactNumbers: List<Contact>? = null,
        contactEmails: List<Email>? = null,
    ): UserAggregate {
        val newProfile = profile.copy(
            firstNames = (firstNames ?: profile.firstNames).map { it.trim() },
            familyName = familyName ?: profile.familyName,
            dateOfBirth = dateOfBirth ?: profile.dateOfBirth,
            ethnicity = ethnicity ?: profile.ethnicity,
            gender = gender ?: profile.gender,
            isDisabled = isDisabled ?: profile.isDisabled,
            designation = designation ?: profile.designation,
            saceNumber = saceNumber ?: profile.saceNumber,
            persalNumber = persalNumber ?: profile.persalNumber,
            jurisdiction = jurisdiction ?: profile.jurisdiction,
            contactNumbers = contactNumbers ?: profile.contactNumbers,
            contactEmails = contactEmails ?: profile.contactEmails,
        )
        return copy(profile = newProfile)
    }

    /**
     * Creates and returns a new copy of [UserAggregate] with updated account
     * credentials.
     *
     * ### Example
     *
     * ```kotlin
     * val userWithNewEmail = user.withUpdatedCredentials(
     *     email = Email("new.email@example.com")
     * )
     * ```
     *
     * @param username Updated unique account username.
     * @param email Updated primary email address.
     * @return A new [UserAggregate] instance containing the updated
     *    credentials.
     */
    fun withUpdatedCredentials(
        username: String? = null,
        email: Email? = null,
    ): UserAggregate {
        val newCredentials = credentials.copy(
            username = username ?: credentials.username,
            email = email ?: credentials.email,
        )
        return copy(credentials = newCredentials)
    }

    /**
     * Creates and returns a new copy of [UserAggregate] with an updated
     * lifecycle status.
     *
     * ### Example
     *
     * ```kotlin
     * val suspendedUser = user.withUpdatedStatus(status = UserStatus.Suspended)
     * ```
     *
     * @param status Updated account lifecycle status ([UserStatus]).
     * @return A new [UserAggregate] instance with the updated status.
     */
    fun withUpdatedStatus(
        status: UserStatus? = null,
    ): UserAggregate {
        return copy(
            status = status ?: this.status
        )
    }

    companion object {
        /**
         * Creates a default, newly initialized [UserAggregate] instance with a
         * generated UUID v7 ID, default [UserCredentials], default [UserProfile],
         * and [UserStatus.Active] status.
         *
         * ### Example
         *
         * ```kotlin
         * val newUser = UserAggregate.default()
         * ```
         *
         * @return A new default [UserAggregate] instance.
         */
        @OptIn(ExperimentalUuidApi::class)
        fun default(): UserAggregate {
            return UserAggregate(
                id = UserId(Uuid.generateV7()),
                credentials = UserCredentials.default(),
                profile = UserProfile.default(),
                status = UserStatus.Active,
            )
        }
    }

}

/**
 * Typealias representing the core [UserAggregate]. Use `User` as a concise
 * domain shorthand throughout the application.
 */
typealias User = UserAggregate
