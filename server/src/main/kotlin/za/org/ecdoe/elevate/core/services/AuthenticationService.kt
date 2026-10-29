package za.org.ecdoe.elevate.core.services

import org.koin.core.component.KoinComponent
import org.koin.core.component.get
import za.org.ecdoe.elevate.dto.AuthResponse
import za.org.ecdoe.elevate.dto.SignupRequest
import za.org.ecdoe.elevate.security.auth.jwt.JwtManager
import za.org.ecdoe.elevate.value.UserId

class AuthenticationService : KoinComponent {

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

    suspend fun validatePassword(id: UserId, password: String) {
        val userService = get<UserService>()

        val usr = userService.getUserById(id)

    }


    fun signUp(
        request: SignupRequest

    ) {



    }

}

class RegistrationService : KoinComponent {
    private val userService = get<UserService>()


    fun registerUser() {

    }
}