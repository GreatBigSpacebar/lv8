package za.org.ecdoe.elevate.rx

import kotlinx.serialization.Serializable
import za.org.ecdoe.elevate.UserStatus
import za.org.ecdoe.elevate.value.Contact
import za.org.ecdoe.elevate.value.UserId

sealed interface DomainEvent

data class UserContactAdded(
    val id: UserId,
    val contact: Contact,
) : DomainEvent

data class UserRegistered(
    val id: UserId,
    val username: String,
    val email: String,
) : DomainEvent

data class UserProfileUpdated(
    val id: UserId,
    val fullName: String,
) : DomainEvent

data class UserCredentialsUpdated(
    val id: UserId,
    val username: String,
    val email: String,
) : DomainEvent

data class UserStatusChanged(
    val id: UserId,
    val previous: UserStatus,
    val current: UserStatus,
) : DomainEvent

data class UserPasswordUpdated(
    val id: UserId,
) : DomainEvent

data class UsersArchived(
    val ids: Set<UserId>,
) : DomainEvent

data class ArchivedUsersDeleted(
    val count: Int,
) : DomainEvent

data class CertificateAwarded(
    val id: UserId,
    val certificateCode: String,
) : DomainEvent

data class CertificateRevoked(
    val id: UserId,
    val certificateCode: String,
) : DomainEvent

data class BadgeAwarded(
    val id: UserId,
    val badgeName: String,
) : DomainEvent

data class BadgeRevoked(
    val id: UserId,
    val badgeName: String,
) : DomainEvent

@Serializable
data class DomainEventRecord(
    val id: String,
    val type: String,
    val userId: String,
    val timestamp: Long,
    val summary: String,
    val detail: String? = null,
)
