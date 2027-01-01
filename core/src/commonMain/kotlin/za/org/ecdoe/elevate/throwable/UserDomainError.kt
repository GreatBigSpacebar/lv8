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

    data class Forbidden(val reason: String = "You do not have permission for this action") :
        UserDomainError(reason)

    data class InvalidTransition(val from: UserStatus, val to: UserStatus) :
        UserDomainError("Invalid account status transition from $from to $to")

    data class InviteInvalid(val reason: String = "The invitation token is invalid, expired, or does not match this email address.") :
        UserDomainError(reason)

    data class RateLimited(val reason: String = "Too many attempts. Please try again later.") :
        UserDomainError(reason)

    data class SelfReviewBlocked(val reason: String = "You cannot review or approve your own evidence submission.") :
        UserDomainError(reason)

    data class LastAdminProtected(val reason: String = "Cannot remove or disable the last provincial administrator.") :
        UserDomainError(reason)

    data class PrivilegeEscalation(val reason: String = "Cannot grant a permission or scope you do not hold.") :
        UserDomainError(reason)

    data class EndpointDisabled(val reason: String = "This endpoint has been disabled for security reasons.") :
        UserDomainError(reason)

    data class UploadRejected(val reason: String) :
        UserDomainError(reason)
}
