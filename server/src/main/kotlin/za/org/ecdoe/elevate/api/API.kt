package za.org.ecdoe.elevate.api

import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.plugins.cors.routing.CORS
import io.ktor.server.plugins.statuspages.StatusPages
import io.ktor.server.response.respond
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.route
import io.ktor.server.routing.routing
import za.org.ecdoe.elevate.api.config.configureContentNegotiation
import za.org.ecdoe.elevate.api.routing.authn.authenticationRouting
import za.org.ecdoe.elevate.api.routing.authn.userRouting
import za.org.ecdoe.elevate.data.schema.SchemaEnvironment
import za.org.ecdoe.elevate.dto.ApiErrorResponse
import za.org.ecdoe.elevate.sayHello
import za.org.ecdoe.elevate.throwable.UserDomainError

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
        System.getenv("CORS_ALLOWED_ORIGIN")?.takeIf { it.isNotBlank() }?.let { allowHost(it) }
    }

    install(StatusPages) {
        exception<UserDomainError.InvalidCredentials> { call, err ->
            call.respond(HttpStatusCode.Unauthorized, ApiErrorResponse("InvalidCredentials", err.message ?: "Unauthorized"))
        }
        exception<UserDomainError.AccountRestricted> { call, err ->
            call.respond(HttpStatusCode.Forbidden, ApiErrorResponse("AccountRestricted", err.message ?: "Forbidden"))
        }
        exception<UserDomainError.ArchivedProfileLocked> { call, err ->
            call.respond(HttpStatusCode.Conflict, ApiErrorResponse("ArchivedProfileLocked", err.message ?: "Conflict"))
        }
        exception<UserDomainError.UserNotFound> { call, err ->
            call.respond(HttpStatusCode.NotFound, ApiErrorResponse("UserNotFound", err.message ?: "Not found"))
        }
        exception<UserDomainError.EmailAlreadyExists> { call, err ->
            call.respond(HttpStatusCode.Conflict, ApiErrorResponse("EmailAlreadyExists", err.message ?: "Conflict"))
        }
        exception<UserDomainError.UsernameAlreadyExists> { call, err ->
            call.respond(HttpStatusCode.Conflict, ApiErrorResponse("UsernameAlreadyExists", err.message ?: "Conflict"))
        }
        exception<UserDomainError.IdentifierAlreadyExists> { call, err ->
            call.respond(HttpStatusCode.Conflict, ApiErrorResponse("IdentifierAlreadyExists", err.message ?: "Conflict"))
        }
        exception<UserDomainError.PrerequisiteNotMet> { call, err ->
            call.respond(HttpStatusCode.Conflict, ApiErrorResponse("PrerequisiteNotMet", err.message ?: "Conflict"))
        }
        exception<IllegalArgumentException> { call, err ->
            call.respond(HttpStatusCode.BadRequest, ApiErrorResponse("ValidationError", err.message ?: "Bad request"))
        }
    }

    routing {
        get("/health") {
            call.respond(
                HttpStatusCode.OK,
                mapOf(
                    "status" to "ok",
                    "service" to "elevate-server",
                    "storage" to if (SchemaEnvironment.isPostgresConfigured) "postgresql" else "in-memory",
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
    }
}

const val API_VERSION = 1
private const val BASE_ROUTE = "/api/v$API_VERSION"
