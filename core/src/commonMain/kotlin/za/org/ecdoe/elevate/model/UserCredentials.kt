package za.org.ecdoe.elevate

import kotlinx.serialization.Serializable
import za.org.ecdoe.elevate.value.Email

/**
 * Holds authentication credentials and identity handles for a user
 * account.
 *
 * Example:
 * ```kotlin
 * val credentials = UserCredentials(
 *     email = Email("teacher@school.gov.za"),
 *     username = "johndoe"
 * )
 * ```
 *
 * @property email The primary email address used for login and account
 *    communications.
 * @property username The unique username handle associated with the
 *    account.
 */
@Serializable
data class UserCredentials(
    var email: Email = Email("user@example.com"),
    var username: String = "awsmuser",
) {
    companion object {
        fun default() = UserCredentials(
            email = Email("user@example.com"),
            username = "awsmuser",
        )
    }
}
