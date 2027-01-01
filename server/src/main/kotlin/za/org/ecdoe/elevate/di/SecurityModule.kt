package za.org.ecdoe.elevate.di

import de.mkammerer.argon2.Argon2
import de.mkammerer.argon2.Argon2Factory
import org.koin.core.qualifier.named
import org.koin.dsl.module
import za.org.ecdoe.elevate.security.EmailSender
import za.org.ecdoe.elevate.security.MalwareScanner
import za.org.ecdoe.elevate.security.OutboxEmailSender
import za.org.ecdoe.elevate.security.PolicyMalwareScanner
import za.org.ecdoe.elevate.security.SlidingWindowRateLimiter
import za.org.ecdoe.elevate.security.auth.jwt.JwtManager
import za.org.ecdoe.elevate.security.auth.jwt.JwtManager_Impl
import za.org.ecdoe.elevate.security.auth.password.PasswordHashProvider
import za.org.ecdoe.elevate.security.auth.password.PasswordHasher_Argon2

val AUTH_RATE_LIMITER = named("authRateLimiter")
val SENSITIVE_RATE_LIMITER = named("sensitiveRateLimiter")

fun securityModule() = module {
    single<Argon2> { Argon2Factory.create(Argon2Factory.Argon2Types.ARGON2id) }
    single<PasswordHashProvider> { PasswordHasher_Argon2(get()) }
    single<JwtManager> { JwtManager_Impl() }
    single<EmailSender> { OutboxEmailSender() }
    single<MalwareScanner> { PolicyMalwareScanner() }
    single(AUTH_RATE_LIMITER) { SlidingWindowRateLimiter(maxAttempts = 20, windowSeconds = 60) }
    single(SENSITIVE_RATE_LIMITER) { SlidingWindowRateLimiter(maxAttempts = 8, windowSeconds = 300) }
}
