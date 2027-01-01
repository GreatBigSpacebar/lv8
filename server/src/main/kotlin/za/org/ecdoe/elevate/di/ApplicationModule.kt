package za.org.ecdoe.elevate.di

import org.koin.dsl.module
import za.org.ecdoe.elevate.data.repository.AuthRepository
import za.org.ecdoe.elevate.data.repository.DomainEventRepository
import za.org.ecdoe.elevate.data.repository.ElevatePlatformStore
import za.org.ecdoe.elevate.data.repository.PortfolioRepository
import za.org.ecdoe.elevate.data.repository.UserRepository
import za.org.ecdoe.elevate.rx.DefaultEventPublisher
import za.org.ecdoe.elevate.rx.EventPublisher
import za.org.ecdoe.elevate.security.EmailSender
import za.org.ecdoe.elevate.security.MalwareScanner
import za.org.ecdoe.elevate.security.auth.jwt.JwtManager
import za.org.ecdoe.elevate.security.auth.password.PasswordHashProvider
import za.org.ecdoe.elevate.services.AccountSecurityService
import za.org.ecdoe.elevate.services.AuthenticationService
import za.org.ecdoe.elevate.services.AuthorizationService
import za.org.ecdoe.elevate.services.InviteAndSettingsService
import za.org.ecdoe.elevate.services.LearningService
import za.org.ecdoe.elevate.services.PortfolioService
import za.org.ecdoe.elevate.services.ReportingService
import za.org.ecdoe.elevate.services.UserService

fun applicationModule() = module {
    single<EventPublisher> { DefaultEventPublisher() }

    single<AuthorizationService> {
        AuthorizationService(
            store = get<ElevatePlatformStore>(),
            userRepository = get<UserRepository>(),
        )
    }

    single<InviteAndSettingsService> {
        InviteAndSettingsService(
            store = get<ElevatePlatformStore>(),
            authz = get<AuthorizationService>(),
            emailSender = get<EmailSender>(),
        )
    }

    single<AccountSecurityService> {
        AccountSecurityService(
            store = get<ElevatePlatformStore>(),
            userRepository = get<UserRepository>(),
            authz = get<AuthorizationService>(),
            emailSender = get<EmailSender>(),
        )
    }

    single<LearningService> {
        LearningService(
            store = get<ElevatePlatformStore>(),
            userRepository = get<UserRepository>(),
            portfolioRepository = get<PortfolioRepository>(),
            authz = get<AuthorizationService>(),
            malwareScanner = get<MalwareScanner>(),
        )
    }

    single<ReportingService> {
        ReportingService(
            store = get<ElevatePlatformStore>(),
            userRepository = get<UserRepository>(),
            authz = get<AuthorizationService>(),
            learningService = get<LearningService>(),
        )
    }

    single<UserService> {
        UserService(
            userRepository = get<UserRepository>(),
            eventRepository = get<DomainEventRepository>(),
            eventPublisher = get<EventPublisher>(),
            authz = get<AuthorizationService>(),
            accountSecurityService = get<AccountSecurityService>(),
        )
    }

    single<PortfolioService> {
        PortfolioService(
            userRepository = get<UserRepository>(),
            portfolioRepository = get<PortfolioRepository>(),
            eventRepository = get<DomainEventRepository>(),
            eventPublisher = get<EventPublisher>(),
            authz = get<AuthorizationService>(),
            store = get<ElevatePlatformStore>(),
        )
    }

    single<AuthenticationService> {
        AuthenticationService(
            authRepository = get<AuthRepository>(),
            userRepository = get<UserRepository>(),
            eventRepository = get<DomainEventRepository>(),
            passwordHashProvider = get<PasswordHashProvider>(),
            jwtManager = get<JwtManager>(),
            authz = get<AuthorizationService>(),
            inviteService = get<InviteAndSettingsService>(),
            accountSecurityService = get<AccountSecurityService>(),
        )
    }
}
