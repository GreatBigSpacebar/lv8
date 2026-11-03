package za.org.ecdoe.elevate.core.services

import org.koin.core.component.KoinComponent
import org.koin.core.component.get
import za.org.ecdoe.elevate.UserCredentials
import za.org.ecdoe.elevate.UserProfile
import za.org.ecdoe.elevate.UserStatus
import za.org.ecdoe.elevate.aggregate.User
import za.org.ecdoe.elevate.data.repository.UserRepository
import za.org.ecdoe.elevate.dto.UpdateProfileRequest
import za.org.ecdoe.elevate.security.auth.password.PasswordHashProvider
import za.org.ecdoe.elevate.value.Email
import za.org.ecdoe.elevate.value.UserId


class UserService(
    private val userRepository: UserRepository,
) : KoinComponent {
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


    // --- Command / Mutation Operations ---


    suspend fun updateProfile(id: UserId, updatedProfile: UpdateProfileRequest): Result<User> {
        val existingUser = userRepository.findById(id) ?: return Result.failure(
            NoSuchElementException("User with ID '$id' not found.")
        )

        if (existingUser.isArchived()) {
            return Result.failure(IllegalStateException("Cannot modify an archived user."))
        }

        return Result.failure(IllegalArgumentException("change thie params")) // TODO : change the params
    }

    suspend fun updateCredentials(id: UserId, updatedCredentials: UserCredentials) {
        userRepository.upsertAccount(
            id = id,
            username = updatedCredentials.username,
            email = updatedCredentials.email,
        )
    }

    // --- Status & Lifecycle Operations ---

    suspend fun updateUserStatus(id: UserId, status: UserStatus) {

        userRepository.upsertAccount(status = status)
    }

    suspend fun lockUser(id: UserId) {
        updateUserStatus(id, UserStatus.Locked)
    }

    suspend fun suspendUser(id: UserId) {
        updateUserStatus(id, UserStatus.Suspended)
    }

    suspend fun activateUser(id: UserId) {
        updateUserStatus(id, UserStatus.Active)
    }

    suspend fun archiveUser(id: UserId) {

        updateUserStatus(id, UserStatus.Archived)
    }

    suspend fun archiveUsers(ids: Set<UserId>) {
        if (ids.isEmpty()) return
        userRepository.archiveAll(ids)
    }

    // --- Validation Helpers ---

    suspend fun validateCredentials(credentials: UserCredentials) {
        require(credentials.username.isNotBlank()) {
            "Username cannot be blank."
        }
        require(credentials.username.length < 65) {
            "Username cannot exceed 64 characters."
        }
        userRepository.confirmUniqueCredentials(credentials)
    }

    @Deprecated("needs an update, do not use.")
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

    suspend fun validatePassword(id: UserId, password: String): Boolean =
        userRepository.findById(id)?.let {
            val passwordHashProvider = get<PasswordHashProvider>()
            return passwordHashProvider.verifyPassword(
                userRepository.getPasswordHash(it.id)!!,
                password
            )
        } ?: false


    suspend fun validatePassword(username: String, password: String): Boolean =
        userRepository.findByUsername(username)?.let {
            val passwordHashProvider = get<PasswordHashProvider>()
            return passwordHashProvider.verifyPassword(
                userRepository.getPasswordHash(it.id)!!,
                password
            )
        } ?: false

    suspend fun validatePassword(email: Email, password: String): Boolean =
        userRepository.findByEmail(email)?.let {
            val passwordHashProvider = get<PasswordHashProvider>()
            return passwordHashProvider.verifyPassword(
                userRepository.getPasswordHash(it.id)!!,
                password
            )
        } ?: false

    private suspend fun getToken(userId: UserId): String? = userRepository.getPasswordHash(userId)
}