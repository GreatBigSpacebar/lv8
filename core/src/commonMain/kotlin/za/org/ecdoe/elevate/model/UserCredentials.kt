package za.org.ecdoe.elevate

import kotlinx.serialization.Serializable
import za.org.ecdoe.elevate.value.Email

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
