package za.org.ecdoe.elevate.security.auth.password

interface PasswordHashProvider {
    fun generateHash(password: String): String
    fun verifyPassword(hash: String, password: String): Boolean
}