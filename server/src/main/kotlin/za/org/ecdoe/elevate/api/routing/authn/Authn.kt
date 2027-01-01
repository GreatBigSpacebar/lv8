package za.org.ecdoe.elevate.api.routing.authn

import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.auth.authenticate
import io.ktor.server.auth.jwt.JWTPrincipal
import io.ktor.server.auth.principal
import io.ktor.server.plugins.origin
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Routing
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.put
import io.ktor.server.routing.route
import org.koin.ktor.ext.get
import za.org.ecdoe.elevate.Designation
import za.org.ecdoe.elevate.ElevateCatalog
import za.org.ecdoe.elevate.UserCredentials
import za.org.ecdoe.elevate.UserStatus
import za.org.ecdoe.elevate.api.API_VERSION
import za.org.ecdoe.elevate.data.repository.DomainEventRepository
import za.org.ecdoe.elevate.di.AUTH_RATE_LIMITER
import za.org.ecdoe.elevate.di.SENSITIVE_RATE_LIMITER
import za.org.ecdoe.elevate.dto.ApiErrorResponse
import za.org.ecdoe.elevate.dto.ArchiveUsersRequest
import za.org.ecdoe.elevate.dto.BulkOperationResponse
import za.org.ecdoe.elevate.dto.ChangePasswordRequest
import za.org.ecdoe.elevate.dto.EmailVerificationConfirmDto
import za.org.ecdoe.elevate.dto.LoginRequest
import za.org.ecdoe.elevate.dto.MessageResponse
import za.org.ecdoe.elevate.dto.PasswordResetConfirmDto
import za.org.ecdoe.elevate.dto.PasswordResetRequestDto
import za.org.ecdoe.elevate.dto.PortfolioActionRequest
import za.org.ecdoe.elevate.dto.PurgeArchivedRequest
import za.org.ecdoe.elevate.dto.SignupRequest
import za.org.ecdoe.elevate.dto.SignupSettingsResponse
import za.org.ecdoe.elevate.dto.UpdateCredentialsRequest
import za.org.ecdoe.elevate.dto.UpdatePasswordRequest
import za.org.ecdoe.elevate.dto.UpdateProfileRequest
import za.org.ecdoe.elevate.dto.UpdateStatusRequest
import za.org.ecdoe.elevate.dto.UserDetailResponse
import za.org.ecdoe.elevate.security.SlidingWindowRateLimiter
import za.org.ecdoe.elevate.security.auth.jwt.JwtClaims
import za.org.ecdoe.elevate.services.AccountSecurityService
import za.org.ecdoe.elevate.services.AuthenticationService
import za.org.ecdoe.elevate.services.AuthorizationService
import za.org.ecdoe.elevate.services.InviteAndSettingsService
import za.org.ecdoe.elevate.services.LearningService
import za.org.ecdoe.elevate.services.PortfolioService
import za.org.ecdoe.elevate.services.UserService
import za.org.ecdoe.elevate.throwable.UserDomainError
import za.org.ecdoe.elevate.value.Email
import za.org.ecdoe.elevate.value.UserId
import za.org.ecdoe.elevate.value.uid
import kotlin.time.Instant

internal fun ApplicationCall.requireActorId(): UserId {
    val principal = principal<JWTPrincipal>()
        ?: throw UserDomainError.InvalidCredentials("Missing authenticated principal")
    val rawId = principal.getClaim(JwtClaims.Claim.USER_ID, String::class)
        ?: throw UserDomainError.InvalidCredentials("Missing user claim")
    return rawId.uid
}

private fun ApplicationCall.rateLimitKey(bucket: String): String =
    "$bucket:${request.origin.remoteAddress}"

fun Routing.authenticationRouting() {
    route(AuthnModuleRoute) {
        get("/signup-mode") {
            val mode = get<InviteAndSettingsService>().getSignupMode()
            call.respond(HttpStatusCode.OK, SignupSettingsResponse(mode))
        }

        post("/signin") {
            val limiter = get<SlidingWindowRateLimiter>(AUTH_RATE_LIMITER)
            if (!limiter.tryAcquire(call.rateLimitKey("signin"))) {
                throw UserDomainError.RateLimited()
            }
            val req = call.receive<LoginRequest>()
            val response = get<AuthenticationService>().login(req.username, req.password)
            call.respond(HttpStatusCode.OK, response)
        }

        post("/signup") {
            val limiter = get<SlidingWindowRateLimiter>(SENSITIVE_RATE_LIMITER)
            if (!limiter.tryAcquire(call.rateLimitKey("signup"))) {
                throw UserDomainError.RateLimited()
            }
            val req = call.receive<SignupRequest>()
            val user = get<AuthenticationService>().signUp(req)
            call.respond(HttpStatusCode.Created, user)
        }

        post("/signout") {
            call.respond(HttpStatusCode.OK, MessageResponse("Signed out successfully"))
        }

        // Disabled per Phase 0: open unauthenticated password reset is prohibited
        post("/forgot-password") {
            throw UserDomainError.EndpointDisabled(
                "Unauthenticated password reset is disabled. Use /authn/password-reset/request with a verified reset link.",
            )
        }

        post("/password-reset/request") {
            val limiter = get<SlidingWindowRateLimiter>(SENSITIVE_RATE_LIMITER)
            if (!limiter.tryAcquire(call.rateLimitKey("pwreset_req"))) {
                throw UserDomainError.RateLimited()
            }
            val req = call.receive<PasswordResetRequestDto>()
            get<AccountSecurityService>().requestPasswordResetLink(Email(req.email.trim()))
            call.respond(
                HttpStatusCode.OK,
                MessageResponse("If an account exists for that email address, a reset link has been queued."),
            )
        }

        post("/password-reset/confirm") {
            val limiter = get<SlidingWindowRateLimiter>(SENSITIVE_RATE_LIMITER)
            if (!limiter.tryAcquire(call.rateLimitKey("pwreset_confirm"))) {
                throw UserDomainError.RateLimited()
            }
            val req = call.receive<PasswordResetConfirmDto>()
            get<AuthenticationService>().completePasswordResetWithToken(
                email = Email(req.email.trim()),
                token = req.token,
                newPassword = req.new_password,
            )
            call.respond(HttpStatusCode.OK, MessageResponse("Password has been reset. Please sign in with your new password."))
        }

        post("/email-verify/confirm") {
            val limiter = get<SlidingWindowRateLimiter>(SENSITIVE_RATE_LIMITER)
            if (!limiter.tryAcquire(call.rateLimitKey("email_verify"))) {
                throw UserDomainError.RateLimited()
            }
            val req = call.receive<EmailVerificationConfirmDto>()
            get<AccountSecurityService>().confirmEmailVerification(Email(req.email.trim()), req.token)
            call.respond(HttpStatusCode.OK, MessageResponse("Email address verified."))
        }

        authenticate("auth-jwt") {
            post("/change-password") {
                val actor = call.requireActorId()
                val req = call.receive<ChangePasswordRequest>()
                get<AuthenticationService>().changePassword(actor, req.current_password, req.new_password)
                call.respond(HttpStatusCode.OK, MessageResponse("Password updated. All other sessions have been revoked."))
            }

            post("/signout-all") {
                val actor = call.requireActorId()
                get<AccountSecurityService>().revokeSessions(actor, actor, "User requested sign-out from all devices")
                call.respond(HttpStatusCode.OK, MessageResponse("All active sessions have been revoked."))
            }
        }
    }
}

fun Routing.userRouting() {
    route(UserModuleRoute) {
        authenticate("auth-jwt") {
            get("/my-user") {
                val actor = call.requireActorId()
                val userService = get<UserService>()
                val authz = get<AuthorizationService>()
                val learning = get<LearningService>()
                val user = userService.getUserById(actor, actor)
                    ?: return@get call.respond(
                        HttpStatusCode.NotFound,
                        ApiErrorResponse("UserNotFound", "User not found"),
                    )
                val portfolio = get<PortfolioService>().getPortfolio(actor, actor)
                val meta = userService.getAccountMetadata(actor)
                call.respond(
                    HttpStatusCode.OK,
                    UserDetailResponse(
                        user = user,
                        portfolio = portfolio,
                        awards = learning.getAwardsForUser(actor),
                        cptd_summary = learning.getCptdCycleSummary(actor),
                        roles = authz.getRoleAssignments(actor),
                        direct_grants = authz.getDirectGrants(actor),
                        ts_created = meta?.first,
                        ts_updated = meta?.second,
                        update_password = meta?.third ?: false,
                        email_verified = authz.isEmailVerified(actor),
                    ),
                )
            }

            get("/directory") {
                val actor = call.requireActorId()
                val query = call.request.queryParameters["q"]
                val status = call.request.queryParameters["status"]?.let {
                    runCatching { UserStatus.valueOf(it) }.getOrNull()
                }
                val designation = call.request.queryParameters["designation"]?.let {
                    Designation.of(it)
                }
                val jurisdiction = call.request.queryParameters["jurisdiction"]
                val page = call.request.queryParameters["page"]?.toIntOrNull() ?: 0
                val pageSize = call.request.queryParameters["pageSize"]?.toIntOrNull() ?: 20

                val pageResponse = get<UserService>().getDirectory(
                    actor = actor,
                    query = query,
                    status = status,
                    designation = designation,
                    jurisdiction = jurisdiction,
                    pageSize = pageSize,
                    page = page,
                )
                call.respond(HttpStatusCode.OK, pageResponse)
            }

            get("/{id}") {
                val actor = call.requireActorId()
                val userId = call.parameters["id"]?.uid
                    ?: return@get call.respond(HttpStatusCode.BadRequest, ApiErrorResponse("BadRequest", "Invalid user ID"))
                val userService = get<UserService>()
                val authz = get<AuthorizationService>()
                val learning = get<LearningService>()
                val user = userService.getUserById(actor, userId)
                    ?: return@get call.respond(HttpStatusCode.NotFound, ApiErrorResponse("UserNotFound", "User not found"))
                val portfolio = get<PortfolioService>().getPortfolio(actor, userId)
                val meta = userService.getAccountMetadata(userId)
                call.respond(
                    HttpStatusCode.OK,
                    UserDetailResponse(
                        user = user,
                        portfolio = portfolio,
                        awards = learning.getAwardsForUser(userId),
                        cptd_summary = learning.getCptdCycleSummary(userId),
                        roles = authz.getRoleAssignments(userId),
                        direct_grants = authz.getDirectGrants(userId),
                        ts_created = meta?.first,
                        ts_updated = meta?.second,
                        update_password = meta?.third ?: false,
                        email_verified = authz.isEmailVerified(userId),
                    ),
                )
            }

            put("/{id}/profile") {
                val actor = call.requireActorId()
                val userId = call.parameters["id"]?.uid
                    ?: return@put call.respond(HttpStatusCode.BadRequest, ApiErrorResponse("BadRequest", "Invalid user ID"))
                val req = call.receive<UpdateProfileRequest>()
                get<UserService>().updateProfile(actor, userId, req)
                val updated = get<UserService>().getUserById(actor, userId)
                if (updated != null) {
                    call.respond(HttpStatusCode.OK, updated)
                } else {
                    call.respond(HttpStatusCode.OK, MessageResponse("Profile updated"))
                }
            }

            put("/{id}/credentials") {
                val actor = call.requireActorId()
                val userId = call.parameters["id"]?.uid
                    ?: return@put call.respond(HttpStatusCode.BadRequest, ApiErrorResponse("BadRequest", "Invalid user ID"))
                val req = call.receive<UpdateCredentialsRequest>()
                get<UserService>().updateCredentials(
                    actor = actor,
                    id = userId,
                    updatedCredentials = UserCredentials(Email(req.email.trim()), req.username.trim()),
                    updatePasswordFlag = req.update_password,
                )
                call.respond(HttpStatusCode.OK, MessageResponse("Credentials updated"))
            }

            put("/{id}/password") {
                val actor = call.requireActorId()
                val userId = call.parameters["id"]?.uid
                    ?: return@put call.respond(HttpStatusCode.BadRequest, ApiErrorResponse("BadRequest", "Invalid user ID"))
                val req = call.receive<UpdatePasswordRequest>()
                get<AuthenticationService>().adminSetPassword(actor, userId, req.password)
                call.respond(HttpStatusCode.OK, MessageResponse("Password reset by administrator"))
            }

            put("/{id}/status") {
                val actor = call.requireActorId()
                val userId = call.parameters["id"]?.uid
                    ?: return@put call.respond(HttpStatusCode.BadRequest, ApiErrorResponse("BadRequest", "Invalid user ID"))
                val req = call.receive<UpdateStatusRequest>()
                get<UserService>().updateUserStatus(actor, userId, req.status, req.reason)
                call.respond(HttpStatusCode.OK, MessageResponse("Status updated to ${req.status}"))
            }

            post("/archive") {
                val actor = call.requireActorId()
                val req = call.receive<ArchiveUsersRequest>()
                val count = get<UserService>().archiveUsers(actor, req.ids, req.reason)
                call.respond(HttpStatusCode.OK, BulkOperationResponse(count, "Archived $count account(s)"))
            }

            post("/purge-archived") {
                val actor = call.requireActorId()
                val req = call.receive<PurgeArchivedRequest>()
                val count = get<UserService>().hardDeleteArchived(
                    actor,
                    Instant.fromEpochSeconds(req.before_epoch_seconds),
                    req.reason,
                )
                call.respond(
                    HttpStatusCode.OK,
                    BulkOperationResponse(count, "Permanently deleted $count archived account(s)"),
                )
            }

            get("/{id}/portfolio") {
                val actor = call.requireActorId()
                val userId = call.parameters["id"]?.uid
                    ?: return@get call.respond(HttpStatusCode.BadRequest, ApiErrorResponse("BadRequest", "Invalid user ID"))
                call.respond(HttpStatusCode.OK, get<PortfolioService>().getPortfolio(actor, userId))
            }

            post("/{id}/portfolio/certificates") {
                val actor = call.requireActorId()
                val userId = call.parameters["id"]?.uid
                    ?: return@post call.respond(HttpStatusCode.BadRequest, ApiErrorResponse("BadRequest", "Invalid user ID"))
                val req = call.receive<PortfolioActionRequest>()
                call.respond(HttpStatusCode.OK, get<PortfolioService>().awardCertificate(actor, userId, req.value, req.reason))
            }

            delete("/{id}/portfolio/certificates/{code}") {
                val actor = call.requireActorId()
                val userId = call.parameters["id"]?.uid
                    ?: return@delete call.respond(HttpStatusCode.BadRequest, ApiErrorResponse("BadRequest", "Invalid user ID"))
                val code = call.parameters["code"]
                    ?: return@delete call.respond(HttpStatusCode.BadRequest, ApiErrorResponse("BadRequest", "Missing code"))
                call.respond(HttpStatusCode.OK, get<PortfolioService>().revokeCertificate(actor, userId, code))
            }

            post("/{id}/portfolio/badges") {
                val actor = call.requireActorId()
                val userId = call.parameters["id"]?.uid
                    ?: return@post call.respond(HttpStatusCode.BadRequest, ApiErrorResponse("BadRequest", "Invalid user ID"))
                val req = call.receive<PortfolioActionRequest>()
                call.respond(HttpStatusCode.OK, get<PortfolioService>().awardBadge(actor, userId, req.value, req.reason))
            }

            delete("/{id}/portfolio/badges/{name}") {
                val actor = call.requireActorId()
                val userId = call.parameters["id"]?.uid
                    ?: return@delete call.respond(HttpStatusCode.BadRequest, ApiErrorResponse("BadRequest", "Invalid user ID"))
                val name = call.parameters["name"]
                    ?: return@delete call.respond(HttpStatusCode.BadRequest, ApiErrorResponse("BadRequest", "Missing badge name"))
                call.respond(HttpStatusCode.OK, get<PortfolioService>().revokeBadge(actor, userId, name))
            }
        }
    }

    route("/api/v$API_VERSION") {
        get("/catalog/certificates") {
            call.respond(HttpStatusCode.OK, ElevateCatalog.certificates)
        }
        get("/catalog/badges") {
            call.respond(HttpStatusCode.OK, ElevateCatalog.badges)
        }
        authenticate("auth-jwt") {
            get("/activity") {
                val limit = call.request.queryParameters["limit"]?.toIntOrNull() ?: 50
                val type = call.request.queryParameters["type"]
                call.respond(HttpStatusCode.OK, get<DomainEventRepository>().listRecent(limit, type))
            }
        }
    }
}

const val AuthnModuleRoute = "/authn"
const val UserModuleRoute = "/api/v$API_VERSION/user"
