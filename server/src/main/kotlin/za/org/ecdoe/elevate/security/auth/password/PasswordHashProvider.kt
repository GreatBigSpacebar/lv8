package za.org.ecdoe.elevate.security.auth.password

interface PasswordHashProvider {
    fun generateHash(password: String): String
    fun verifyPassword(hash: String, password: String): Boolean

    companion object {
        const val DUMMY_HASH =
            "\$argon2id\$v=19\$m=65536,t=3,p=2\$tUONiKHpPpaW5TB9lYuSgw\$koa5yOgdtlJMkFRk6LWtCjfLfEKjblMV3ejSv903RcE"
    }
}
