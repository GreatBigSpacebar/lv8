package za.org.ecdoe.elevate

import io.ktor.server.application.Application
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import org.koin.ktor.ext.get
import za.org.ecdoe.elevate.di.dataModule
import za.org.ecdoe.elevate.api.configureApi
import za.org.ecdoe.elevate.security.configureAuthentication
import za.org.ecdoe.elevate.di.securityModule
import za.org.ecdoe.elevate.security.auth.jwt.JwtManager

fun main() {
    embeddedServer(Netty, port = 8080, host = "0.0.0.0", module = Application::module)
        .start(wait = true)
}

fun Application.module() {
    configureKoinKtorIntegration(securityModule(), dataModule())
    configureAuthentication(get<JwtManager>())
    configureApi()

}
