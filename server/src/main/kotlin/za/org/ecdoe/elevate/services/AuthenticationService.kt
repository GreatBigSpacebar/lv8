package za.org.ecdoe.elevate.services

import org.koin.core.component.KoinComponent
import org.koin.core.component.get
import za.org.ecdoe.elevate.data.repository.AuthRepository
import za.org.ecdoe.elevate.dto.AuthResponse
import za.org.ecdoe.elevate.dto.SignupRequest
import za.org.ecdoe.elevate.security.auth.jwt.JwtManager
import za.org.ecdoe.elevate.security.auth.password.PasswordHashProvider
import za.org.ecdoe.elevate.value.Email
import za.org.ecdoe.elevate.value.UserId

class AuthenticationService(
    private val authRepository: AuthRepository,
    private val passwordHashProvider: PasswordHashProvider,
) : KoinComponent {

    suspend fun login(
        username: String, password: String,
    ): AuthResponse {


        val userService = get<UserService>()
        val jwtManager = get<JwtManager>()
        val uid = userService.getUserByUsername(username)?.id
        requireNotNull(uid)


        val token = jwtManager.makeToken(
            userId = uid
        )
        return AuthResponse(
            token = token, username = username
        )
    }


    fun signUp(
        request: SignupRequest

    ) {


    }

    /**
     * Verifies whether the raw plain-text password matches the stored hash for
     * a given user ID.
     *
     * Executes in constant-time using [PasswordHashProvider.DUMMY_HASH] if the
     * user or password hash is missing to prevent timing side-channel attacks.
     *
     * @param id The [UserId] of the user.
     * @param password The plain-text password to check.
     * @return `true` if the password is valid and matches the user's stored
     *    hash; `false` otherwise.
     */
    suspend fun confirmPassword(id: UserId, password: String): Boolean {
        val hash = authRepository.getPasswordHash(id) ?: PasswordHashProvider.DUMMY_HASH
        return passwordHashProvider.verifyPassword(hash, password)
    }

    /**
     * Verifies whether the raw plain-text password matches the stored hash for
     * a given account username.
     *
     * Executes in constant-time using [PasswordHashProvider.DUMMY_HASH] if the
     * username does not exist or lacks a password hash, mitigating account
     * enumeration side-channel attacks.
     *
     * @param username The account username to look up and verify.
     * @param password The plain-text password to check.
     * @return `true` if the user exists and the password is correct; `false`
     *    otherwise.
     */
    suspend fun confirmPassword(username: String, password: String): Boolean {
        val hash = authRepository.getPasswordHash(username) ?: PasswordHashProvider.DUMMY_HASH
        return passwordHashProvider.verifyPassword(hash, password)
    }

    /**
     * Verifies whether the raw plain-text password matches the stored hash for
     * a given primary email.
     *
     * Executes in constant-time using [PasswordHashProvider.DUMMY_HASH] if the
     * email address is not found or lacks a password hash, mitigating email
     * enumeration side-channel attacks.
     *
     * @param email The primary [Email] value object of the user.
     * @param password The plain-text password to check.
     * @return `true` if the user exists and the password is correct; `false`
     *    otherwise.
     */
    suspend fun confirmPassword(email: Email, password: String): Boolean {
        val hash = authRepository.getPasswordHash(email) ?: PasswordHashProvider.DUMMY_HASH
        return passwordHashProvider.verifyPassword(hash, password)
    }
}

class RegistrationService : KoinComponent {
    private val userService = get<UserService>()


    fun registerUser() {

    }
}
