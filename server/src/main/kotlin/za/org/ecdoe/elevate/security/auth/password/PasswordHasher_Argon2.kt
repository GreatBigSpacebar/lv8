package za.org.ecdoe.elevate.security.auth.password

import de.mkammerer.argon2.Argon2

class PasswordHasher_Argon2(
    private val argon2: Argon2,
    private val iterations: Int = 3,
    private val memoryKiB: Int = 65536,
    private val parallelism: Int = 1,
) : PasswordHashProvider {

    override fun hashPassword(plainPassword: String): String {
        val chars = plainPassword.toCharArray()
        return try {
            argon2.hash(iterations, memoryKiB, parallelism, chars)
        } finally {
            argon2.wipeArray(chars)
        }
    }

    override fun verifyPassword(hash: String, plainPassword: String): Boolean {
        val chars = plainPassword.toCharArray()
        return try {
            argon2.verify(hash, chars)
        } catch (_: Exception) {
            false
        } finally {
            argon2.wipeArray(chars)
        }
    }
}
