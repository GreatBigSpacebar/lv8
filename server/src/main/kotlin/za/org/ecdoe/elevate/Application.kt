package za.org.ecdoe.elevate

import io.ktor.server.application.Application
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import kotlinx.coroutines.runBlocking
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.ktor.ext.get
import org.slf4j.LoggerFactory
import za.org.ecdoe.elevate.api.configureApi
import za.org.ecdoe.elevate.auth.DefaultRoles
import za.org.ecdoe.elevate.auth.PermissionScope
import za.org.ecdoe.elevate.auth.RoleAssignment
import za.org.ecdoe.elevate.auth.RoleKey
import za.org.ecdoe.elevate.data.repository.ElevatePlatformStore
import za.org.ecdoe.elevate.data.repository.UserRepository
import za.org.ecdoe.elevate.di.applicationModule
import za.org.ecdoe.elevate.di.dataModule
import za.org.ecdoe.elevate.di.securityModule
import za.org.ecdoe.elevate.security.auth.jwt.JwtManager
import za.org.ecdoe.elevate.security.auth.password.PasswordHashProvider
import za.org.ecdoe.elevate.security.configureAuthentication
import za.org.ecdoe.elevate.services.AuthorizationService
import za.org.ecdoe.elevate.value.EducationJurisdiction
import za.org.ecdoe.elevate.value.Email

private val logger = LoggerFactory.getLogger("ElevateMain")

fun main(args: Array<String>) {
    if (args.contains("--bootstrap-admin")) {
        bootstrapProvincialAdmin()
        return
    }
    val port = System.getenv("PORT")?.toIntOrNull() ?: 8080
    embeddedServer(Netty, port = port, host = "0.0.0.0", module = Application::module)
        .start(wait = true)
}

fun Application.module() {
    configureKoinKtorIntegration(securityModule(), dataModule(), applicationModule())
    configureAuthentication(get<JwtManager>(), get<AuthorizationService>())
    configureApi()
}

/**
 * One-time CLI command to create or promote the first provincial administrator
 * without shipping any default privileged password in code or migrations.
 */
private fun bootstrapProvincialAdmin() = runBlocking {
    val emailRaw = System.getenv("ELEVATE_BOOTSTRAP_ADMIN_EMAIL")?.trim()
        ?: error("ELEVATE_BOOTSTRAP_ADMIN_EMAIL is required for --bootstrap-admin")
    val username = System.getenv("ELEVATE_BOOTSTRAP_ADMIN_USERNAME")?.trim()
        ?: error("ELEVATE_BOOTSTRAP_ADMIN_USERNAME is required for --bootstrap-admin")
    val password = System.getenv("ELEVATE_BOOTSTRAP_ADMIN_PASSWORD")
        ?: error("ELEVATE_BOOTSTRAP_ADMIN_PASSWORD is required for --bootstrap-admin")
    require(password.length >= 12) { "Bootstrap admin password must be at least 12 characters." }

    val koinApp = startKoin {
        modules(securityModule(), dataModule(), applicationModule())
    }
    try {
        val userRepo = koinApp.koin.get<UserRepository>()
        val hasher = koinApp.koin.get<PasswordHashProvider>()
        val store = koinApp.koin.get<ElevatePlatformStore>()
        val authz = koinApp.koin.get<AuthorizationService>()

        val email = Email(emailRaw)
        val existing = userRepo.findByEmail(email) ?: userRepo.findByUsername(username)
        val adminId = existing?.id ?: userRepo.createAccountWithProfile(
            username = username,
            email = email,
            passwordHash = hasher.hashPassword(password),
            firstNames = listOf("Provincial"),
            familyName = "Administrator",
            designation = Designation.Official,
            jurisdiction = EducationJurisdiction.HeadOffice,
            schoolEmis = null,
        )

        val assignments = store.userRoles.getOrPut(adminId) { mutableListOf() }
        if (assignments.none { it.role.key == RoleKey.Admin && it.scope == PermissionScope.Province }) {
            assignments += RoleAssignment(DefaultRoles.admin, PermissionScope.Province)
        }
        store.emailVerified[adminId] = true
        authz.recordAudit(adminId, "admin.bootstrapped", "user", adminId.toString(), detail = "CLI --bootstrap-admin")
        logger.info("Provincial administrator bootstrapped successfully (userId={}).", adminId)
    } finally {
        stopKoin()
    }
}
