package za.org.ecdoe.elevate.security.auth.jwt

import org.slf4j.LoggerFactory
import java.security.SecureRandom
import java.util.Base64

object JwtEnvironment {
    private val logger = LoggerFactory.getLogger(JwtEnvironment::class.java)

    val SECRET: String = System.getenv("JWT_SECRET")?.takeIf { it.isNotBlank() } ?: run {
        val bytes = ByteArray(32)
        SecureRandom().nextBytes(bytes)
        val generated = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
        logger.warn("JWT_SECRET is not set. Using an ephemeral random secret for this run (tokens reset on restart). Set JWT_SECRET for persistent/production deployments.")
        generated
    }

    val ISSUER: String = System.getenv("JWT_ISSUER") ?: "za.org.ecdoe.elevate"
    val AUDIENCE: String = System.getenv("JWT_AUDIENCE") ?: "elevate-clients"
    val REALM: String = System.getenv("JWT_REALM") ?: "Elevate API"
    val EXPIRES_IN_SECONDS: Long = System.getenv("JWT_EXPIRES_SECONDS")?.toLongOrNull() ?: 3600L * 24L
}
