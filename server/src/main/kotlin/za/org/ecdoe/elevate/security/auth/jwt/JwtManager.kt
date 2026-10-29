package za.org.ecdoe.elevate.security.auth.jwt

import com.auth0.jwt.JWTVerifier
import za.org.ecdoe.elevate.value.UserId

interface JwtManager {
    fun makeToken(userId: UserId): String
    fun verify(token: String)
    fun verifier(): JWTVerifier
}

