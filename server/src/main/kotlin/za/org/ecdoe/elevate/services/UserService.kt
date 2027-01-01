package za.org.ecdoe.elevate.services

import za.org.ecdoe.elevate.UserCredentials
import za.org.ecdoe.elevate.UserStatus
import za.org.ecdoe.elevate.aggregate.User
import za.org.ecdoe.elevate.data.repository.UserRepository
import za.org.ecdoe.elevate.dto.UpdateProfileRequest
import za.org.ecdoe.elevate.security.auth.password.PasswordHashProvider
import za.org.ecdoe.elevate.value.Email
import za.org.ecdoe.elevate.value.UserId

/**
 * Service managing user domain operations including account querying, profile mutations,
 * account status lifecycle transitions, and secure password verification.
 *
 * All password validation methods execute in constant-time using [PasswordHashProvider.DUMMY_HASH]
 * to prevent side-channel username and email enumeration timing attacks.
 *
 * @property userRepository Repository interface for persisting and querying user accounts and profiles.
 * @property passwordHashProvider Provider for Argon2 password hashing and verification.
 *
 * @sample
 * ```kotlin
 * val userService: UserService = get()
 * val user = userService.getUserByUsername("john.doe")
 * if (user != null) {
 *     val isValid = userService.validatePassword("john.doe", "SecureP@ss123")
 * }
 * ```
 */
internal class UserService(
    private val userRepository: UserRepository,
    private val passwordHashProvider: PasswordHashProvider,
) {
    // --- Query Operations ---

    /**
     * Retrieves a user aggregate by its unique [UserId].
     *
     * @param id The unique identifier of the user to find.
     * @return The [User] aggregate if found, or `null` if no user exists with the given ID.
     */
    suspend fun getUserById(id: UserId): User? = userRepository.findById(id)

    /**
     * Retrieves a user aggregate by their primary email address.
     *
     * @param email The [Email] value object of the user.
     * @return The [User] aggregate if found, or `null` if no match exists.
     */
    suspend fun getUserByEmail(email: Email): User? = userRepository.findByEmail(email)

    /**
     * Retrieves a user aggregate by their unique account username.
     *
     * @param username The account username string.
     * @return The [User] aggregate if found, or `null` if no match exists.
     */
    suspend fun getUserByUsername(username: String): User? = userRepository.findByUsername(username)

    /**
     * Efficiently retrieves a collection of users by a set of [UserId] keys.
     *
     * @param ids A set of unique user identifiers to query.
     * @return A list of matching [User] aggregates, or an empty list if [ids] is empty or no matches exist.
     */
    suspend fun getUsersByIds(ids: Set<UserId>): List<User> {
        if (ids.isEmpty()) return emptyList()
        return userRepository.findByIds(ids)
    }

    // --- Command / Mutation Operations ---

    /**
     * Updates profile details for an existing, non-archived user.
     *
     * @param id The [UserId] of the user profile to update.
     * @param updatedProfile The DTO containing updated profile fields.
     *
     * @throws NoSuchElementException If no user account with the specified [id] exists in the system.
     * @throws IllegalArgumentException If the target user is archived and cannot be edited.
     *
     * @sample
     * ```kotlin
     * userService.updateProfile(
     *     id = userId,
     *     updatedProfile = UpdateProfileRequest(
     *         id = userId,
     *         first_names = listOf("Jane"),
     *         family_name = "Doe",
     *         // ... other profile attributes
     *     )
     * )
     * ```
     */
    suspend fun updateProfile(id: UserId, updatedProfile: UpdateProfileRequest) {
        val existingUser = userRepository.findById(id)
            ?: throw NoSuchElementException("Could not find a user with id:{${id.value}}")

        require(!existingUser.isArchived()) { "Cannot edit an archived user's profile" }

        userRepository.upsertProfile(
            userId = id,
            firstNames = updatedProfile.first_names,
            familyName = updatedProfile.family_name,
            date_of_birth = updatedProfile.date_of_birth,
            ethnicity = updatedProfile.ethnicity,
            gender = updatedProfile.gender,
            is_disabled = updatedProfile.is_disabled,
            designation = updatedProfile.designation,
            sace_number = updatedProfile.sace_number,
            persal_number = updatedProfile.persal_number,
            jurisdiction = updatedProfile.jurisdiction,
            contacts = updatedProfile.contact_numbers,
            emails = updatedProfile.contact_emails,
        )
    }

    /**
     * Updates primary account credentials (username and primary email) for a user account.
     *
     * @param id The [UserId] of the user account.
     * @param updatedCredentials The new username and email credentials to persist.
     */
    suspend fun updateCredentials(id: UserId, updatedCredentials: UserCredentials) {
        validateCredentials(updatedCredentials)
        userRepository.upsertAccount(
            id = id,
            username = updatedCredentials.username,
            email = updatedCredentials.email,
        )
    }

    // --- Status & Lifecycle Operations ---

    /**
     * Updates the operational lifecycle state of a user account (e.g., [UserStatus.Active],
     * [UserStatus.Locked], [UserStatus.Suspended], or [UserStatus.Archived]).
     *
     * @param id The [UserId] of the account to update.
     * @param status The new target [UserStatus].
     */
    suspend fun updateUserStatus(id: UserId, status: UserStatus) {
        userRepository.upsertAccount(id = id, status = status)
    }

    // --- Validation Helpers ---

    /**
     * Validates account login credentials before persisting.
     *
     * @param credentials The credentials to validate.
     * @throws IllegalArgumentException If username is blank or exceeds 64 characters.
     */
    suspend fun validateCredentials(credentials: UserCredentials) {
        require(credentials.username.isNotBlank()) { "Username cannot be blank." }
        require(credentials.username.length < 65) { "Username cannot exceed 64 characters." }
        userRepository.confirmUniqueCredentials(credentials)
    }


}
