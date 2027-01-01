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

fun Application.configureAuthentication(jwtManager: JwtManager) =
    install(Authentication) {
        jwt("auth-jwt") {
            verifier(jwtManager.verifier())
            validate { credential ->
                val userId = credential.payload.getClaim(JwtClaims.Claim.USER_ID).asString()
                if (!userId.isNullOrBlank()) JWTPrincipal(credential.payload) else null
            }
            challenge { _, _ ->
                call.respond(
                    status = HttpStatusCode.Unauthorized,
                    message = ApiErrorResponse("Unauthorized", "Token is not valid or has expired"),
                )
            }
        }
    }
