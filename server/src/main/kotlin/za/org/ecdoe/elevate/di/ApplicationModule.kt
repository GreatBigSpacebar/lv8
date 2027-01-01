package za.org.ecdoe.elevate.di

import org.koin.core.qualifier.named
import org.koin.dsl.module
import za.org.ecdoe.elevate.data.repository.AuthRepository
import za.org.ecdoe.elevate.data.repository.UserRepository
import za.org.ecdoe.elevate.security.auth.password.PasswordHashProvider
import za.org.ecdoe.elevate.services.AuthenticationService
import za.org.ecdoe.elevate.services.UserService


private const val SERVER_MODULE_NAME = "KoinDI@Elevate:server"

fun applicationModule() = module {

    named(SERVER_MODULE_NAME)

    single<UserService> {
        UserService(
            userRepository = get<UserRepository>(),
            passwordHashProvider = get<PasswordHashProvider>()
        )
    }

    single<AuthenticationService> {
        AuthenticationService(
            authRepository = get<AuthRepository>(),
            passwordHashProvider = get<PasswordHashProvider>()
        )
    }

}
