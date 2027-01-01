package za.org.ecdoe.elevate.security.auth.jwt

import com.auth0.jwt.interfaces.JWTVerifier
import za.org.ecdoe.elevate.value.UserId

interface JwtManager {
    fun makeToken(userId: UserId, capabilities: List<String> = emptyList()): String
    fun verifier(): JWTVerifier
}
