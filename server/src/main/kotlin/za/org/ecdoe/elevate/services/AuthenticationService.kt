package za.org.ecdoe.elevate.services

import za.org.ecdoe.elevate.Designation
import za.org.ecdoe.elevate.Portfolio
import za.org.ecdoe.elevate.UserCredentials
import za.org.ecdoe.elevate.UserStatus
import za.org.ecdoe.elevate.aggregate.User
import za.org.ecdoe.elevate.data.repository.AuthRepository
import za.org.ecdoe.elevate.data.repository.DomainEventRepository
import za.org.ecdoe.elevate.data.repository.PortfolioRepository
import za.org.ecdoe.elevate.data.repository.UserRepository
import za.org.ecdoe.elevate.dto.AuthResponse
import za.org.ecdoe.elevate.dto.SignupRequest
import za.org.ecdoe.elevate.security.auth.jwt.JwtManager
import za.org.ecdoe.elevate.security.auth.password.PasswordHashProvider
import za.org.ecdoe.elevate.throwable.UserDomainError
import za.org.ecdoe.elevate.value.EducationJurisdiction
import za.org.ecdoe.elevate.value.Email
import za.org.ecdoe.elevate.value.Ethnicity
import za.org.ecdoe.elevate.value.Gender
import za.org.ecdoe.elevate.value.UserId
import kotlin.time.Clock

class AuthenticationService(
    private val authRepository: AuthRepository,
    private val userRepository: UserRepository,
    private val portfolioRepository: PortfolioRepository,
    private val eventRepository: DomainEventRepository,
    private val passwordHashProvider: PasswordHashProvider,
    private val jwtManager: JwtManager,
) {
    suspend fun login(identifier: String, password: String): AuthResponse {
        val cleaned = identifier.trim()
        require(cleaned.isNotBlank() && password.isNotBlank()) { "Username/email and password are required." }

        val user = if (cleaned.contains("@")) {
            runCatching { Email(cleaned) }.getOrNull()?.let { userRepository.findByEmail(it) }
        } else {
            userRepository.findByUsername(cleaned)
        }

        val hash = user?.let { authRepository.getPasswordHash(it.id) } ?: PasswordHashProvider.DUMMY_HASH
        val passwordOk = passwordHashProvider.verifyPassword(hash, password)

        if (user == null || !passwordOk) {
            throw UserDomainError.InvalidCredentials()
        }

        when (user.status) {
            UserStatus.Locked,
            UserStatus.Suspended,
            UserStatus.Deleted -> throw UserDomainError.AccountRestricted(user.status)
            UserStatus.Active,
            UserStatus.Archived -> Unit
        }

        val updateRequired = authRepository.isPasswordUpdateRequired(user.id)
        val token = jwtManager.makeToken(
            userId = user.id,
            capabilities = listOf(user.profile.designation.value),
        )

        return AuthResponse(
            token = token,
            username = user.credentials.username,
            userId = user.id.toString(),
            status = user.status,
            isRecoveryMode = user.isArchived(),
            updatePasswordRequired = updateRequired,
        )
    }

    suspend fun signUp(request: SignupRequest): User {
        val credentials = UserCredentials(
            email = Email(request.email.trim()),
            username = request.username.trim(),
        )
        require(credentials.username.isNotBlank()) { "Username cannot be blank." }
        require(credentials.username.length <= 64) { "Username cannot exceed 64 characters." }
        require(request.password.length >= 6) { "Password must be at least 6 characters long." }

        userRepository.confirmUniqueCredentials(credentials)

        val passwordHash = passwordHashProvider.hashPassword(request.password)
        val userId = userRepository.upsertAccount(
            username = credentials.username,
            email = credentials.email,
            passwordHash = passwordHash,
            status = UserStatus.Active,
            updatePassword = false,
        )

        userRepository.upsertProfile(
            userId = userId,
            firstNames = request.first_name?.trim()?.takeIf { it.isNotEmpty() }?.let { listOf(it) }
                ?: listOf(credentials.username),
            familyName = request.family_name?.trim() ?: "",
            date_of_birth = Clock.System.now().epochSeconds,
            ethnicity = Ethnicity.Other,
            gender = Gender.Other,
            is_disabled = false,
            designation = request.designation ?: Designation.Unspecified,
            sace_number = null,
            persal_number = null,
            jurisdiction = request.jurisdiction ?: EducationJurisdiction.Unspecified,
            contacts = emptyList(),
            emails = emptyList(),
        )

        portfolioRepository.save(Portfolio(userId = userId, certificates = emptyList(), badges = emptyList()))
        eventRepository.append(
            type = "UserRegistered",
            userId = userId,
            summary = "Account ${credentials.username} registered",
            detail = credentials.email.value,
        )

        return userRepository.findById(userId) ?: throw UserDomainError.UserNotFound(userId)
    }

    suspend fun resetPassword(identifier: String, newPassword: String) {
        require(newPassword.length >= 6) { "Password must be at least 6 characters long." }
        val cleaned = identifier.trim()
        val user = if (cleaned.contains("@")) {
            userRepository.findByEmail(Email(cleaned))
        } else {
            userRepository.findByUsername(cleaned)
        } ?: throw UserDomainError.InvalidCredentials("No account matches that username or email.")

        val hash = passwordHashProvider.hashPassword(newPassword)
        authRepository.updatePasswordHash(user.id, hash, clearResetFlag = true)
        eventRepository.append(
            type = "UserPasswordUpdated",
            userId = user.id,
            summary = "Password reset completed for ${user.credentials.username}",
        )
    }

    suspend fun updatePassword(id: UserId, newPassword: String) {
        require(newPassword.length >= 6) { "Password must be at least 6 characters long." }
        val user = userRepository.findById(id) ?: throw UserDomainError.UserNotFound(id)
        val hash = passwordHashProvider.hashPassword(newPassword)
        authRepository.updatePasswordHash(id, hash, clearResetFlag = true)
        eventRepository.append(
            type = "UserPasswordUpdated",
            userId = id,
            summary = "Password updated for ${user.credentials.username}",
        )
    }

    suspend fun confirmPassword(id: UserId, password: String): Boolean {
        val hash = authRepository.getPasswordHash(id) ?: PasswordHashProvider.DUMMY_HASH
        return passwordHashProvider.verifyPassword(hash, password)
    }

    suspend fun confirmPassword(username: String, password: String): Boolean {
        val hash = authRepository.getPasswordHash(username) ?: PasswordHashProvider.DUMMY_HASH
        return passwordHashProvider.verifyPassword(hash, password)
    }

    suspend fun confirmPassword(email: Email, password: String): Boolean {
        val hash = authRepository.getPasswordHash(email) ?: PasswordHashProvider.DUMMY_HASH
        return passwordHashProvider.verifyPassword(hash, password)
    }
}
