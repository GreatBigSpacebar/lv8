package za.org.ecdoe.elevate.api

import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.install
import io.ktor.server.plugins.cors.routing.CORS
import io.ktor.server.plugins.statuspages.StatusPages
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.route
import io.ktor.server.routing.routing
import io.ktor.util.AttributeKey
import za.org.ecdoe.elevate.api.config.configureContentNegotiation
import za.org.ecdoe.elevate.api.routing.authn.authenticationRouting
import za.org.ecdoe.elevate.api.routing.authn.userRouting
import za.org.ecdoe.elevate.api.routing.platformRouting
import za.org.ecdoe.elevate.data.schema.SchemaEnvironment
import za.org.ecdoe.elevate.dto.ApiErrorResponse
import za.org.ecdoe.elevate.sayHello
import za.org.ecdoe.elevate.throwable.UserDomainError
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

private val RequestIdKey = AttributeKey<String>("elevate-request-id")

@OptIn(ExperimentalUuidApi::class)
fun ApplicationCall.requestId(): String {
    attributes.getOrNull(RequestIdKey)?.let { return it }
    val id = request.headers["X-Request-Id"]?.takeIf { it.isNotBlank() }?.take(64)
        ?: Uuid.generateV7().toString()
    attributes.put(RequestIdKey, id)
    response.header("X-Request-Id", id)
    return id
}

private suspend fun ApplicationCall.respondError(
    status: HttpStatusCode,
    code: String,
    message: String,
) {
    respond(status, ApiErrorResponse(code = code, message = message, request_id = requestId()))
}

fun Application.configureApi() {
    configureContentNegotiation()

    install(CORS) {
        allowMethod(HttpMethod.Options)
        allowMethod(HttpMethod.Get)
        allowMethod(HttpMethod.Post)
        allowMethod(HttpMethod.Put)
        allowMethod(HttpMethod.Delete)
        allowHeader(HttpHeaders.Authorization)
        allowHeader(HttpHeaders.ContentType)
        allowHeader("X-Request-Id")
        exposeHeader("X-Request-Id")
        System.getenv("CORS_ALLOWED_ORIGIN")?.takeIf { it.isNotBlank() }?.let { allowHost(it) }
    }

    install(StatusPages) {
        exception<UserDomainError.InvalidCredentials> { call, err ->
            call.respondError(HttpStatusCode.Unauthorized, "InvalidCredentials", err.message ?: "Unauthorized")
        }
        exception<UserDomainError.AccountRestricted> { call, err ->
            call.respondError(HttpStatusCode.Forbidden, "AccountRestricted", err.message ?: "Forbidden")
        }
        exception<UserDomainError.Forbidden> { call, err ->
            call.respondError(HttpStatusCode.Forbidden, "Forbidden", err.message ?: "Forbidden")
        }
        exception<UserDomainError.PrivilegeEscalation> { call, err ->
            call.respondError(HttpStatusCode.Forbidden, "PrivilegeEscalation", err.message ?: "Forbidden")
        }
        exception<UserDomainError.SelfReviewBlocked> { call, err ->
            call.respondError(HttpStatusCode.Forbidden, "SelfReviewBlocked", err.message ?: "Self-review is blocked")
        }
        exception<UserDomainError.ArchivedProfileLocked> { call, err ->
            call.respondError(HttpStatusCode.Conflict, "ArchivedProfileLocked", err.message ?: "Conflict")
        }
        exception<UserDomainError.InvalidTransition> { call, err ->
            call.respondError(HttpStatusCode.Conflict, "InvalidTransition", err.message ?: "Invalid status transition")
        }
        exception<UserDomainError.LastAdminProtected> { call, err ->
            call.respondError(HttpStatusCode.Conflict, "LastAdminProtected", err.message ?: "Last admin protected")
        }
        exception<UserDomainError.UserNotFound> { call, err ->
            call.respondError(HttpStatusCode.NotFound, "UserNotFound", err.message ?: "Not found")
        }
        exception<UserDomainError.EmailAlreadyExists> { call, err ->
            call.respondError(HttpStatusCode.Conflict, "EmailAlreadyExists", err.message ?: "Conflict")
        }
        exception<UserDomainError.UsernameAlreadyExists> { call, err ->
            call.respondError(HttpStatusCode.Conflict, "UsernameAlreadyExists", err.message ?: "Conflict")
        }
        exception<UserDomainError.IdentifierAlreadyExists> { call, err ->
            call.respondError(HttpStatusCode.Conflict, "IdentifierAlreadyExists", err.message ?: "Conflict")
        }
        exception<UserDomainError.PrerequisiteNotMet> { call, err ->
            call.respondError(HttpStatusCode.Conflict, "PrerequisiteNotMet", err.message ?: "Conflict")
        }
        exception<UserDomainError.InviteInvalid> { call, err ->
            call.respondError(HttpStatusCode.BadRequest, "InviteInvalid", err.message ?: "Invalid invitation token")
        }
        exception<UserDomainError.UploadRejected> { call, err ->
            call.respondError(HttpStatusCode.BadRequest, "UploadRejected", err.message ?: "Upload rejected")
        }
        exception<UserDomainError.RateLimited> { call, err ->
            call.respondError(HttpStatusCode.TooManyRequests, "RateLimited", err.message ?: "Too many requests")
        }
        exception<UserDomainError.EndpointDisabled> { call, err ->
            call.respondError(HttpStatusCode.Gone, "EndpointDisabled", err.message ?: "Endpoint disabled")
        }
        exception<IllegalArgumentException> { call, err ->
            call.respondError(HttpStatusCode.BadRequest, "ValidationError", err.message ?: "Bad request")
        }
    }

    routing {
        get("/health") {
            call.respond(
                HttpStatusCode.OK,
                mapOf(
                    "status" to "ok",
                    "service" to "elevate-server",
                    "storage" to if (SchemaEnvironment.isPostgresConfigured) "postgresql" else "demo-in-memory",
                ),
            )
        }
        route(BASE_ROUTE) {
            get("/") {
                call.respondText(sayHello("Ktor"))
            }
        }
        authenticationRouting()
        userRouting()
        platformRouting()
    }
}

const val API_VERSION = 1
private const val BASE_ROUTE = "/api/v$API_VERSION"
