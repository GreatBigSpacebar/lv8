package za.org.ecdoe.elevate.api.routing.authn

import io.ktor.http.HttpStatusCode
import io.ktor.server.auth.authenticate
import io.ktor.server.auth.jwt.JWTPrincipal
import io.ktor.server.auth.principal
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
import za.org.ecdoe.elevate.dto.ApiErrorResponse
import za.org.ecdoe.elevate.dto.ArchiveUsersRequest
import za.org.ecdoe.elevate.dto.BulkOperationResponse
import za.org.ecdoe.elevate.dto.ForgotPasswordRequest
import za.org.ecdoe.elevate.dto.LoginRequest
import za.org.ecdoe.elevate.dto.PortfolioActionRequest
import za.org.ecdoe.elevate.dto.PurgeArchivedRequest
import za.org.ecdoe.elevate.dto.SignupRequest
import za.org.ecdoe.elevate.dto.UpdateCredentialsRequest
import za.org.ecdoe.elevate.dto.UpdatePasswordRequest
import za.org.ecdoe.elevate.dto.UpdateProfileRequest
import za.org.ecdoe.elevate.dto.UpdateStatusRequest
import za.org.ecdoe.elevate.dto.UserDetailResponse
import za.org.ecdoe.elevate.security.auth.jwt.JwtClaims
import za.org.ecdoe.elevate.services.AuthenticationService
import za.org.ecdoe.elevate.services.PortfolioService
import za.org.ecdoe.elevate.services.UserService
import za.org.ecdoe.elevate.value.Email
import za.org.ecdoe.elevate.value.uid
import kotlin.time.Instant

fun Routing.authenticationRouting() {
    route(AuthnModuleRoute) {
        post("/signin") {
            val req = call.receive<LoginRequest>()
            val response = get<AuthenticationService>().login(req.username, req.password)
            call.respond(HttpStatusCode.OK, response)
        }

        post("/signup") {
            val req = call.receive<SignupRequest>()
            val user = get<AuthenticationService>().signUp(req)
            call.respond(HttpStatusCode.Created, user)
        }

        post("/signout") {
            call.respond(HttpStatusCode.OK, mapOf("message" to "Signed out successfully"))
        }

        post("/forgot-password") {
            val req = call.receive<ForgotPasswordRequest>()
            get<AuthenticationService>().resetPassword(req.identifier, req.new_password)
            call.respond(HttpStatusCode.OK, mapOf("message" to "Password updated"))
        }
    }
}

fun Routing.userRouting() {
    route(UserModuleRoute) {
        authenticate("auth-jwt") {
            get("/my-user") {
                val principal = call.principal<JWTPrincipal>()
                val rawId = principal?.getClaim(JwtClaims.Claim.USER_ID, String::class)
                    ?: return@get call.respond(
                        HttpStatusCode.Unauthorized,
                        ApiErrorResponse("Unauthorized", "Missing user claim"),
                    )

                val userId = rawId.uid
                val userService = get<UserService>()
                val user = userService.getUserById(userId)
                    ?: return@get call.respond(
                        HttpStatusCode.NotFound,
                        ApiErrorResponse("UserNotFound", "User not found"),
                    )
                val portfolio = get<PortfolioService>().getPortfolio(userId)
                val meta = userService.getAccountMetadata(userId)
                call.respond(
                    HttpStatusCode.OK,
                    UserDetailResponse(
                        user = user,
                        portfolio = portfolio,
                        ts_created = meta?.first,
                        ts_updated = meta?.second,
                        update_password = meta?.third ?: false,
                    ),
                )
            }

            get("/directory") {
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
                val userId = call.parameters["id"]?.uid
                    ?: return@get call.respond(HttpStatusCode.BadRequest, ApiErrorResponse("BadRequest", "Invalid user ID"))
                val userService = get<UserService>()
                val user = userService.getUserById(userId)
                    ?: return@get call.respond(HttpStatusCode.NotFound, ApiErrorResponse("UserNotFound", "User not found"))
                val portfolio = get<PortfolioService>().getPortfolio(userId)
                val meta = userService.getAccountMetadata(userId)
                call.respond(
                    HttpStatusCode.OK,
                    UserDetailResponse(user, portfolio, meta?.first, meta?.second, meta?.third ?: false),
                )
            }

            put("/{id}/profile") {
                val userId = call.parameters["id"]?.uid
                    ?: return@put call.respond(HttpStatusCode.BadRequest, ApiErrorResponse("BadRequest", "Invalid user ID"))
                val req = call.receive<UpdateProfileRequest>()
                get<UserService>().updateProfile(userId, req)
                val updated = get<UserService>().getUserById(userId)
                if (updated != null) {
                    call.respond(HttpStatusCode.OK, updated)
                } else {
                    call.respond(HttpStatusCode.OK, mapOf("message" to "Profile updated"))
                }
            }

            put("/{id}/credentials") {
                val userId = call.parameters["id"]?.uid
                    ?: return@put call.respond(HttpStatusCode.BadRequest, ApiErrorResponse("BadRequest", "Invalid user ID"))
                val req = call.receive<UpdateCredentialsRequest>()
                get<UserService>().updateCredentials(
                    id = userId,
                    updatedCredentials = UserCredentials(Email(req.email.trim()), req.username.trim()),
                    updatePasswordFlag = req.update_password,
                )
                call.respond(HttpStatusCode.OK, mapOf("message" to "Credentials updated"))
            }

            put("/{id}/password") {
                val userId = call.parameters["id"]?.uid
                    ?: return@put call.respond(HttpStatusCode.BadRequest, ApiErrorResponse("BadRequest", "Invalid user ID"))
                val req = call.receive<UpdatePasswordRequest>()
                get<AuthenticationService>().updatePassword(userId, req.password)
                call.respond(HttpStatusCode.OK, mapOf("message" to "Password updated"))
            }

            put("/{id}/status") {
                val userId = call.parameters["id"]?.uid
                    ?: return@put call.respond(HttpStatusCode.BadRequest, ApiErrorResponse("BadRequest", "Invalid user ID"))
                val req = call.receive<UpdateStatusRequest>()
                get<UserService>().updateUserStatus(userId, req.status)
                call.respond(HttpStatusCode.OK, mapOf("message" to "Status updated to ${req.status}"))
            }

            post("/archive") {
                val req = call.receive<ArchiveUsersRequest>()
                val count = get<UserService>().archiveUsers(req.ids)
                call.respond(HttpStatusCode.OK, BulkOperationResponse(count, "Archived $count account(s)"))
            }

            post("/purge-archived") {
                val req = call.receive<PurgeArchivedRequest>()
                val count = get<UserService>().hardDeleteArchived(Instant.fromEpochSeconds(req.before_epoch_seconds))
                call.respond(
                    HttpStatusCode.OK,
                    BulkOperationResponse(count, "Permanently deleted $count archived account(s)"),
                )
            }

            get("/{id}/portfolio") {
                val userId = call.parameters["id"]?.uid
                    ?: return@get call.respond(HttpStatusCode.BadRequest, ApiErrorResponse("BadRequest", "Invalid user ID"))
                call.respond(HttpStatusCode.OK, get<PortfolioService>().getPortfolio(userId))
            }

            post("/{id}/portfolio/certificates") {
                val userId = call.parameters["id"]?.uid
                    ?: return@post call.respond(HttpStatusCode.BadRequest, ApiErrorResponse("BadRequest", "Invalid user ID"))
                val req = call.receive<PortfolioActionRequest>()
                call.respond(HttpStatusCode.OK, get<PortfolioService>().awardCertificate(userId, req.value))
            }

            delete("/{id}/portfolio/certificates/{code}") {
                val userId = call.parameters["id"]?.uid
                    ?: return@delete call.respond(HttpStatusCode.BadRequest, ApiErrorResponse("BadRequest", "Invalid user ID"))
                val code = call.parameters["code"]
                    ?: return@delete call.respond(HttpStatusCode.BadRequest, ApiErrorResponse("BadRequest", "Missing code"))
                call.respond(HttpStatusCode.OK, get<PortfolioService>().revokeCertificate(userId, code))
            }

            post("/{id}/portfolio/badges") {
                val userId = call.parameters["id"]?.uid
                    ?: return@post call.respond(HttpStatusCode.BadRequest, ApiErrorResponse("BadRequest", "Invalid user ID"))
                val req = call.receive<PortfolioActionRequest>()
                call.respond(HttpStatusCode.OK, get<PortfolioService>().awardBadge(userId, req.value))
            }

            delete("/{id}/portfolio/badges/{name}") {
                val userId = call.parameters["id"]?.uid
                    ?: return@delete call.respond(HttpStatusCode.BadRequest, ApiErrorResponse("BadRequest", "Invalid user ID"))
                val name = call.parameters["name"]
                    ?: return@delete call.respond(HttpStatusCode.BadRequest, ApiErrorResponse("BadRequest", "Missing badge name"))
                call.respond(HttpStatusCode.OK, get<PortfolioService>().revokeBadge(userId, name))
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
