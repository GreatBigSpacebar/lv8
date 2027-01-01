package za.org.ecdoe.elevate.di

import org.koin.dsl.module
import za.org.ecdoe.elevate.data.repository.AuthRepository
import za.org.ecdoe.elevate.data.repository.DomainEventRepository
import za.org.ecdoe.elevate.data.repository.PortfolioRepository
import za.org.ecdoe.elevate.data.repository.UserRepository
import za.org.ecdoe.elevate.rx.DefaultEventPublisher
import za.org.ecdoe.elevate.rx.EventPublisher
import za.org.ecdoe.elevate.security.auth.jwt.JwtManager
import za.org.ecdoe.elevate.security.auth.password.PasswordHashProvider
import za.org.ecdoe.elevate.services.AuthenticationService
import za.org.ecdoe.elevate.services.PortfolioService
import za.org.ecdoe.elevate.services.UserService

fun applicationModule() = module {
    single<EventPublisher> { DefaultEventPublisher() }

    single<UserService> {
        UserService(
            userRepository = get<UserRepository>(),
            eventRepository = get<DomainEventRepository>(),
            eventPublisher = get<EventPublisher>(),
            passwordHashProvider = get<PasswordHashProvider>(),
        )
    }

    single<PortfolioService> {
        PortfolioService(
            userRepository = get<UserRepository>(),
            portfolioRepository = get<PortfolioRepository>(),
            eventRepository = get<DomainEventRepository>(),
            eventPublisher = get<EventPublisher>(),
        )
    }

    single<AuthenticationService> {
        AuthenticationService(
            authRepository = get<AuthRepository>(),
            userRepository = get<UserRepository>(),
            portfolioRepository = get<PortfolioRepository>(),
            eventRepository = get<DomainEventRepository>(),
            passwordHashProvider = get<PasswordHashProvider>(),
            jwtManager = get<JwtManager>(),
        )
    }
}
