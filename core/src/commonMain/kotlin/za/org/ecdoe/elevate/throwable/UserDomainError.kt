package za.org.ecdoe.elevate.throwable

import za.org.ecdoe.elevate.value.Email
import za.org.ecdoe.elevate.value.UserId

sealed class UserDomainError(override val message: String?, override val cause: Throwable?) :
    Throwable(
        message,
        cause
    ) {
    data class UserNotFound(val id: UserId, override val cause: Throwable?) :
        UserDomainError("User with ID ${id.value} not found", cause)

    data class EmailAlreadyExists(val email: Email, override val cause: Throwable?) :
        UserDomainError("User with email ${email.value} already exists", cause)

    data class UsernameAlreadyExists(val username: String, override val cause: Throwable?) :
        UserDomainError("User with username $username already exists", cause)
}