package za.org.ecdoe.elevate

import io.ktor.server.application.Application
import io.ktor.server.application.install
import org.koin.core.module.Module
import org.koin.dsl.koinConfiguration
import org.koin.ktor.plugin.Koin
import org.koin.logger.slf4jLogger
import za.org.ecdoe.elevate.di.dataModule
import za.org.ecdoe.elevate.di.applicationModule
import za.org.ecdoe.elevate.di.securityModule

val koinConfig = koinConfiguration {
    modules(dataModule(), securityModule(), applicationModule())
}

fun Application.configureKoinKtorIntegration(vararg modules: Module) {
    install(Koin) {
        slf4jLogger()
        modules(*modules)
    }
}