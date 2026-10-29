package za.org.ecdoe.elevate.core.services

import za.org.ecdoe.elevate.aggregate.User
import za.org.ecdoe.elevate.UserCredentials
import za.org.ecdoe.elevate.UserProfile
import za.org.ecdoe.elevate.UserRepository
import za.org.ecdoe.elevate.UserStatus
import za.org.ecdoe.elevate.aggregate.isArchived
import za.org.ecdoe.elevate.value.Email
import za.org.ecdoe.elevate.value.UserId
import kotlin.time.Instant

class UserService(
    private val userRepository: UserRepository,
) {
    // --- Query Operations ---

    suspend fun getUserById(id: UserId): User? {
        return userRepository.findById(id)
    }
    suspend fun getPasswordHashById(id: UserId): User? {
        return userRepository.findById(id)
    }

    suspend fun getUserByEmail(email: Email): User? {
        return userRepository.findByEmail(email)
    }

    suspend fun getUserByUsername(username: String): User? {
        return userRepository.findByUsername(username)
    }

    suspend fun getUsersByIds(ids: Set<UserId>): List<User> {
        if (ids.isEmpty()) return emptyList()
        return userRepository.findByIds(ids)
    }


    suspend fun existsByEmail(email: Email): Boolean {
        return userRepository.existsByEmail(email)
    }

    suspend fun existsByUsername(username: String): Boolean {
        return userRepository.existsByUsername(username)
    }

    // --- Command / Mutation Operations ---

    suspend fun registerUser(
        user: User,
        passwordHash: String
    ): Result<User> {
        val validatedCredentials =
            validateCredentials(user.credentials).getOrElse { return Result.failure(it) }
        val validatedProfile = validateProfile(user.profile).getOrElse { return Result.failure(it) }

        if (userRepository.existsByEmail(validatedCredentials.email)) {
            return Result.failure(IllegalArgumentException("Email address ${validatedCredentials.email} already exists."))
        }
        if (userRepository.existsByUsername(validatedCredentials.username)) {
            return Result.failure(IllegalArgumentException("Username ${validatedCredentials.username} already exists."))
        }

        val validatedUser = user.copy(
            credentials = validatedCredentials,
            profile = validatedProfile
        )

        return userRepository.create(validatedUser)
    }




    suspend fun updateProfile(id: UserId, updatedProfile: UserProfile): Result<User> {
        val existingUser = userRepository.findById(id) ?: return Result.failure(
            NoSuchElementException("User with ID '$id' not found.")
        )

        if (existingUser.isArchived()) {
            return Result.failure(IllegalStateException("Cannot modify an archived user."))
        }

        val validatedProfile =
            validateProfile(updatedProfile).getOrElse { return Result.failure(it) }
        return userRepository.updateProfile(id, validatedProfile)
    }

    suspend fun updateCredentials(id: UserId, updatedCredentials: UserCredentials): Result<User> {
        val existingUser = userRepository.findById(id) ?: return Result.failure(
            NoSuchElementException("User with ID '$id' not found.")
        )

        if (existingUser.isArchived()) {
            return Result.failure(IllegalStateException("Cannot modify an archived user."))
        }

        val validatedCredentials =
            validateCredentials(updatedCredentials).getOrElse { return Result.failure(it) }

        if (existingUser.credentials.email != validatedCredentials.email &&
            userRepository.existsByEmail(validatedCredentials.email)
        ) {
            return Result.failure(IllegalArgumentException("Email address ${validatedCredentials.email} already exists."))
        }

        if (existingUser.credentials.username != validatedCredentials.username &&
            userRepository.existsByUsername(validatedCredentials.username)
        ) {
            return Result.failure(IllegalArgumentException("Username ${validatedCredentials.username} already exists."))
        }

        return userRepository.updateCredentials(id, validatedCredentials)
    }

    // --- Status & Lifecycle Operations ---

    suspend fun updateUserStatus(id: UserId, status: UserStatus): Result<Unit> {
        val user = userRepository.findById(id)
            ?: return Result.failure(NoSuchElementException("User with ID '$id' not found."))

        if (user.status == status) return Result.success(Unit)

        return userRepository.updateStatus(id, status)
    }

    suspend fun lockUser(id: UserId): Result<Unit> {
        return updateUserStatus(id, UserStatus.Locked)
    }

    suspend fun suspendUser(id: UserId): Result<Unit> {
        return updateUserStatus(id, UserStatus.Suspended)
    }

    suspend fun activateUser(id: UserId): Result<Unit> {
        return updateUserStatus(id, UserStatus.Active)
    }

    suspend fun archiveUser(id: UserId): Result<Unit> {
        val user = userRepository.findById(id)
            ?: return Result.failure(NoSuchElementException("User with ID '$id' not found."))

        if (user.isArchived()) return Result.success(Unit)

        return userRepository.updateStatus(id, UserStatus.Archived)
    }

    suspend fun archiveUsers(ids: Set<UserId>): Result<Int> {
        if (ids.isEmpty()) return Result.success(0)
        return userRepository.archiveAll(ids)
    }

    suspend fun hardDeleteArchived(before: Instant): Result<Int> {
        return userRepository.hardDeleteArchived(before)
    }

    // --- Validation Helpers ---

    fun validateCredentials(credentials: UserCredentials): Result<UserCredentials> {
        if (credentials.username.isBlank()) {
            return Result.failure(IllegalArgumentException("Username cannot be blank."))
        }
        if (credentials.username.length > 64) {
            return Result.failure(IllegalArgumentException("Username exceeds maximum length of 64 characters."))
        }
        return Result.success(credentials)
    }

    fun validateProfile(profile: UserProfile): Result<UserProfile> {
        profile.firstNames.forEach { name ->
            if (name.length > UserProfile.FirstNameMaxLength) return Result.failure(
                IllegalArgumentException("The first name '$name' exceeds character limit of ${UserProfile.FirstNameMaxLength}.")
            )
        }

        if (profile.familyName.length > UserProfile.FamilyNameMaxLength) return Result.failure(
            IllegalArgumentException("The family name '${profile.familyName}' exceeds character limit of ${UserProfile.FamilyNameMaxLength}.")
        )

        return Result.success(profile)
    }
    suspend fun validatePasswordHash(){}

    fun getToken(username: String) {
        TODO("Not yet implemented")
    }
}