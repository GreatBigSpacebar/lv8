package za.org.ecdoe.elevate.security

import io.ktor.http.HttpStatusCode
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.auth.Authentication
import io.ktor.server.auth.jwt.JWTPrincipal
import io.ktor.server.auth.jwt.jwt
import io.ktor.server.response.respond
import za.org.ecdoe.elevate.dto.ApiErrorResponse
import za.org.ecdoe.elevate.security.auth.jwt.JwtClaims
import za.org.ecdoe.elevate.security.auth.jwt.JwtManager
import za.org.ecdoe.elevate.services.AuthorizationService
import za.org.ecdoe.elevate.value.UserId

internal fun Application.configureAuthentication(
    jwtManager: JwtManager,
    authz: AuthorizationService,
) = install(Authentication) {
    jwt("auth-jwt") {
        verifier(jwtManager.verifier())
        validate { credential ->
            val rawUid = credential.payload.getClaim(JwtClaims.Claim.USER_ID).asString()
                ?: return@validate null
            val tokenVersion = credential.payload.getClaim(JwtClaims.Claim.TOKEN_VERSION).asInt()
                ?: 1
            val userId = runCatching { UserId.fromString(rawUid) }.getOrNull() ?: return@validate null
            // Reject revoked sessions immediately by comparing against the current server-side token_version
            val currentVersion = authz.getTokenVersion(userId)
            if (tokenVersion != currentVersion) null else JWTPrincipal(credential.payload)
        }
        challenge { _, _ ->
            call.respond(
                status = HttpStatusCode.Unauthorized,
                message = ApiErrorResponse("Unauthorized", "Token is not valid, revoked, or has expired"),
            )
        }
    }
}
