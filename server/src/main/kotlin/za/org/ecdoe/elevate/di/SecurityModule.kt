package za.org.ecdoe.elevate.di

import de.mkammerer.argon2.Argon2
import de.mkammerer.argon2.Argon2Factory
import org.koin.dsl.module
import za.org.ecdoe.elevate.security.auth.jwt.JwtManager
import za.org.ecdoe.elevate.security.auth.jwt.JwtManager_Impl
import za.org.ecdoe.elevate.security.auth.password.PasswordHashProvider
import za.org.ecdoe.elevate.security.auth.password.PasswordHasher_Argon2

fun securityModule() = module {
    single<Argon2> { Argon2Factory.create(Argon2Factory.Argon2Types.ARGON2id) }
    single<PasswordHashProvider> { PasswordHasher_Argon2(get()) }
    single<JwtManager> { JwtManager_Impl() }
}
