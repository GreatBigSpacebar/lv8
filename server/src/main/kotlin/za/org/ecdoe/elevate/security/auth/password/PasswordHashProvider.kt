package za.org.ecdoe.elevate.security.auth.password

interface PasswordHashProvider {
    fun hashPassword(plainPassword: String): String
    fun verifyPassword(hash: String, plainPassword: String): Boolean

    companion object {
        // Pre-formatted Argon2id placeholder used solely to keep timing uniform when a user is missing.
        const val DUMMY_HASH =
            "\$argon2id\$v=19\$m=65536,t=3,p=1\$c29tZXNhbHQxMjM0NTY\$0000000000000000000000000000000000000000000"
    }
}
