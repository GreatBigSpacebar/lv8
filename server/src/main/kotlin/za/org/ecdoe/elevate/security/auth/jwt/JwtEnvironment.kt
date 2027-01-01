package za.org.ecdoe.elevate.security.auth.jwt

import org.slf4j.LoggerFactory
import za.org.ecdoe.elevate.data.schema.SchemaEnvironment
import java.security.SecureRandom
import java.util.Base64

object JwtEnvironment {
    private val logger = LoggerFactory.getLogger(JwtEnvironment::class.java)

    val SECRET: String = System.getenv("JWT_SECRET")?.takeIf { it.length >= 32 } ?: run {
        if (!SchemaEnvironment.isDemoMode) {
            error(
                "JWT_SECRET (at least 32 characters) must be configured when ELEVATE_DEMO_MODE != true.",
            )
        }
        val bytes = ByteArray(32)
        SecureRandom().nextBytes(bytes)
        val generated = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
        logger.warn(
            "ELEVATE_DEMO_MODE=true and JWT_SECRET is unset/short. Using an ephemeral secret for this demo run only.",
        )
        generated
    }

    val ISSUER: String = System.getenv("JWT_ISSUER") ?: "za.org.ecdoe.elevate"
    val AUDIENCE: String = System.getenv("JWT_AUDIENCE") ?: "elevate-clients"
    val REALM: String = System.getenv("JWT_REALM") ?: "Elevate API"
    val EXPIRES_IN_SECONDS: Long = System.getenv("JWT_EXPIRES_SECONDS")?.toLongOrNull() ?: 3600L * 24L
}
