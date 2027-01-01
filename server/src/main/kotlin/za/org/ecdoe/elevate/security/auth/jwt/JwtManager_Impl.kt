package za.org.ecdoe.elevate.security.auth.jwt

import com.auth0.jwt.JWT
import com.auth0.jwt.algorithms.Algorithm
import com.auth0.jwt.interfaces.JWTVerifier
import za.org.ecdoe.elevate.security.auth.jwt.JwtClaims.Companion.withCapabilities
import za.org.ecdoe.elevate.security.auth.jwt.JwtClaims.Companion.withTokenVersion
import za.org.ecdoe.elevate.security.auth.jwt.JwtClaims.Companion.withUserId
import za.org.ecdoe.elevate.value.UserId
import java.util.Date

class JwtManager_Impl(
    private val secret: String = JwtEnvironment.SECRET,
    private val issuer: String = JwtEnvironment.ISSUER,
    private val audience: String = JwtEnvironment.AUDIENCE,
    private val expiresInSeconds: Long = JwtEnvironment.EXPIRES_IN_SECONDS,
) : JwtManager {

    private val algorithm = Algorithm.HMAC256(secret)

    override fun makeToken(
        userId: UserId,
        capabilities: List<String>,
        tokenVersion: Int,
    ): String {
        val nowMillis = System.currentTimeMillis()
        val expiresAt = Date(nowMillis + expiresInSeconds * 1000L)
        return JWT.create()
            .withIssuer(issuer)
            .withAudience(audience)
            .withIssuedAt(Date(nowMillis))
            .withExpiresAt(expiresAt)
            .withUserId(userId)
            .withCapabilities(capabilities)
            .withTokenVersion(tokenVersion)
            .sign(algorithm)
    }

    override fun verifier(): JWTVerifier =
        JWT.require(algorithm)
            .withIssuer(issuer)
            .withAudience(audience)
            .build()
}
