package za.org.ecdoe.elevate.services

import za.org.ecdoe.elevate.Designation
import za.org.ecdoe.elevate.UserCredentials
import za.org.ecdoe.elevate.UserProfile
import za.org.ecdoe.elevate.UserStatus
import za.org.ecdoe.elevate.aggregate.User
import za.org.ecdoe.elevate.data.repository.AuthRepository
import za.org.ecdoe.elevate.data.repository.DomainEventRepository
import za.org.ecdoe.elevate.data.repository.UserRepository
import za.org.ecdoe.elevate.dto.AuthResponse
import za.org.ecdoe.elevate.dto.SignupRequest
import za.org.ecdoe.elevate.security.auth.jwt.JwtManager
import za.org.ecdoe.elevate.security.auth.password.PasswordHashProvider
import za.org.ecdoe.elevate.throwable.UserDomainError
import za.org.ecdoe.elevate.value.EcdoeGeography
import za.org.ecdoe.elevate.value.EducationJurisdiction
import za.org.ecdoe.elevate.value.Email
import za.org.ecdoe.elevate.value.UserId

internal class AuthenticationService(
    private val authRepository: AuthRepository,
    private val userRepository: UserRepository,
    private val eventRepository: DomainEventRepository,
    private val passwordHashProvider: PasswordHashProvider,
    private val jwtManager: JwtManager,
    private val authz: AuthorizationService,
    private val inviteService: InviteAndSettingsService,
    private val accountSecurityService: AccountSecurityService,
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

        authz.ensureDefaultEducatorRole(user.id)
        val roles = authz.getRoleAssignments(user.id)
        val grants = authz.getDirectGrants(user.id)
        val tokenVersion = authz.getTokenVersion(user.id)
        val updateRequired = authRepository.isPasswordUpdateRequired(user.id)
        val emailVerified = authz.isEmailVerified(user.id)
        val token = jwtManager.makeToken(
            userId = user.id,
            capabilities = roles.map { it.role.key.key }.distinct(),
            tokenVersion = tokenVersion,
        )

        val effectiveGrants = (roles.flatMap { it.role.grants } + grants.map { it.grant })
            .map { it.key }.distinct().sorted()

        return AuthResponse(
            token = token,
            username = user.credentials.username,
            userId = user.id.toString(),
            status = user.status,
            isRecoveryMode = user.isArchived(),
            updatePasswordRequired = updateRequired,
            emailVerified = emailVerified,
            roles = roles.map { "${it.role.key.key}@${it.scope.label()}" },
            grants = effectiveGrants,
        )
    }

    /**
     * Validates name lengths, credentials, and invite token (when TOKEN_ONLY mode is active),
     * then creates account + profile + portfolio atomically and assigns the default educator role.
     */
    suspend fun signUp(request: SignupRequest): User {
        val email = Email(request.email.trim())
        val credentials = UserCredentials(email = email, username = request.username.trim())

        require(credentials.username.isNotBlank()) { "Username cannot be blank." }
        require(credentials.username.length <= 64) { "Username cannot exceed 64 characters." }
        require(request.password.length >= 8) { "Password must be at least 8 characters long." }

        val firstName = request.first_name?.trim()?.takeIf { it.isNotEmpty() } ?: credentials.username
        val familyName = request.family_name?.trim() ?: ""
        require(firstName.length <= UserProfile.FirstNameMaxLength) {
            "First name cannot exceed ${UserProfile.FirstNameMaxLength} characters."
        }
        require(familyName.length <= UserProfile.FamilyNameMaxLength) {
            "Family name cannot exceed ${UserProfile.FamilyNameMaxLength} characters."
        }
        request.school_emis?.takeIf { it.isNotBlank() }?.let { emis ->
            require(EcdoeGeography.findSchoolByEmis(emis) != null) {
                "Unknown school EMIS number: $emis"
            }
        }

        userRepository.confirmUniqueCredentials(credentials)

        // Enforce signup mode & single-use invite token on the server before creating account
        val tempId = UserId()
        inviteService.validateAndConsumeForSignup(email, request.invite_token, tempId)

        val passwordHash = passwordHashProvider.hashPassword(request.password)
        val userId = userRepository.createAccountWithProfile(
            username = credentials.username,
            email = email,
            passwordHash = passwordHash,
            firstNames = listOf(firstName),
            familyName = familyName,
            designation = request.designation ?: Designation.Unspecified,
            jurisdiction = request.jurisdiction ?: EducationJurisdiction.Unspecified,
            schoolEmis = request.school_emis,
        )

        authz.ensureDefaultEducatorRole(userId)
        accountSecurityService.issueEmailVerificationToken(userId, email)

        eventRepository.append(
            type = "UserRegistered",
            userId = userId,
            summary = "Account ${credentials.username} registered",
            detail = email.normalized(),
        )
        authz.recordAudit(
            actorUserId = userId,
            action = "account.registered",
            targetType = "user",
            targetId = userId.toString(),
            detail = "username=${credentials.username}",
        )

        return userRepository.findById(userId) ?: throw UserDomainError.UserNotFound(userId)
    }

    suspend fun changePassword(userId: UserId, currentPassword: String, newPassword: String) {
        require(newPassword.length >= 8) { "New password must be at least 8 characters long." }
        val hash = authRepository.getPasswordHash(userId) ?: throw UserDomainError.UserNotFound(userId)
        if (!passwordHashProvider.verifyPassword(hash, currentPassword)) {
            throw UserDomainError.InvalidCredentials("Current password is incorrect.")
        }
        val newHash = passwordHashProvider.hashPassword(newPassword)
        authRepository.updatePasswordHash(userId, newHash, clearResetFlag = true)
        accountSecurityService.revokeSessions(userId, userId, "Password changed")
        authz.recordAudit(userId, "account.password_changed", "user", userId.toString())
    }

    suspend fun completePasswordResetWithToken(email: Email, token: String, newPassword: String) {
        require(newPassword.length >= 8) { "Password must be at least 8 characters long." }
        val userId = accountSecurityService.consumePasswordResetToken(email, token)
        val newHash = passwordHashProvider.hashPassword(newPassword)
        authRepository.updatePasswordHash(userId, newHash, clearResetFlag = true)
        accountSecurityService.revokeSessions(userId, userId, "Password reset completed")
        authz.recordAudit(userId, "account.password_reset_completed", "user", userId.toString())
    }

    suspend fun adminSetPassword(actor: UserId, targetId: UserId, newPassword: String) {
        require(newPassword.length >= 8) { "Password must be at least 8 characters long." }
        val target = userRepository.findById(targetId) ?: throw UserDomainError.UserNotFound(targetId)
        authz.requirePermission(actor, za.org.ecdoe.elevate.auth.Grant.UserStatus, authz.targetForUser(target))
        val hash = passwordHashProvider.hashPassword(newPassword)
        authRepository.updatePasswordHash(targetId, hash, clearResetFlag = true)
        accountSecurityService.revokeSessions(actor, targetId, "Administrator password reset")
        authz.recordAudit(actor, "account.password_admin_reset", "user", targetId.toString())
    }
}
