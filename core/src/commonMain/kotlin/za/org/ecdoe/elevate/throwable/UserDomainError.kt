package za.org.ecdoe.elevate.throwable

import za.org.ecdoe.elevate.UserStatus
import za.org.ecdoe.elevate.value.Email
import za.org.ecdoe.elevate.value.UserId

sealed class UserDomainError(override val message: String?, override val cause: Throwable? = null) :
    Throwable(message, cause) {

    data class UserNotFound(val id: UserId, override val cause: Throwable? = null) :
        UserDomainError("User with ID ${id.value} not found", cause)

    data class EmailAlreadyExists(val email: Email, override val cause: Throwable? = null) :
        UserDomainError("User with email ${email.value} already exists", cause)

    data class UsernameAlreadyExists(val username: String, override val cause: Throwable? = null) :
        UserDomainError("User with username $username already exists", cause)

    data class IdentifierAlreadyExists(val field: String, val value: String) :
        UserDomainError("$field $value is already assigned to another account")

    data class ArchivedProfileLocked(val id: UserId) :
        UserDomainError("Cannot edit an archived user's profile. Restore account to Active first.")

    data class AccountRestricted(val status: UserStatus) :
        UserDomainError("Sign-in is blocked while account status is $status")

    data class InvalidCredentials(val reason: String = "Invalid username or password") :
        UserDomainError(reason)

    data class PrerequisiteNotMet(val code: String, val missing: Set<String>) :
        UserDomainError("Cannot award $code; missing prerequisite(s): ${missing.joinToString(", ")}")
}
