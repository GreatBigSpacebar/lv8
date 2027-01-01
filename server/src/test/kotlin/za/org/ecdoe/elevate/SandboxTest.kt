package za.org.ecdoe.elevate


import org.koin.core.context.startKoin
import org.koin.plugin.module.dsl.module
import org.koin.test.KoinTest
import org.koin.test.get
import za.org.ecdoe.elevate.di.dataModule
import za.org.ecdoe.elevate.di.securityModule
import za.org.ecdoe.elevate.security.auth.password.PasswordHashProvider
import kotlin.test.BeforeTest
import kotlin.test.Test

class SandboxTest: KoinTest {

    @BeforeTest
    fun setUp(){
        startKoin {
            modules(securityModule())
        }
    }


}