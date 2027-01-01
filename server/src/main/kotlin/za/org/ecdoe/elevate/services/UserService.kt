package za.org.ecdoe.elevate.services

import za.org.ecdoe.elevate.Designation
import za.org.ecdoe.elevate.UserCredentials
import za.org.ecdoe.elevate.UserStatus
import za.org.ecdoe.elevate.aggregate.User
import za.org.ecdoe.elevate.data.repository.DomainEventRepository
import za.org.ecdoe.elevate.data.repository.UserRepository
import za.org.ecdoe.elevate.dto.UpdateProfileRequest
import za.org.ecdoe.elevate.dto.UserDirectoryPageResponse
import za.org.ecdoe.elevate.rx.ArchivedUsersDeleted
import za.org.ecdoe.elevate.rx.EventPublisher
import za.org.ecdoe.elevate.rx.UserContactAdded
import za.org.ecdoe.elevate.rx.UserCredentialsUpdated
import za.org.ecdoe.elevate.rx.UserProfileUpdated
import za.org.ecdoe.elevate.rx.UserStatusChanged
import za.org.ecdoe.elevate.rx.UsersArchived
import za.org.ecdoe.elevate.security.auth.password.PasswordHashProvider
import za.org.ecdoe.elevate.throwable.UserDomainError
import za.org.ecdoe.elevate.value.Email
import za.org.ecdoe.elevate.value.UserId
import kotlin.time.Instant

internal class UserService(
    private val userRepository: UserRepository,
    private val eventRepository: DomainEventRepository,
    private val eventPublisher: EventPublisher,
    private val passwordHashProvider: PasswordHashProvider,
) {
    suspend fun getUserById(id: UserId): User? = userRepository.findById(id)
    suspend fun getUserByEmail(email: Email): User? = userRepository.findByEmail(email)
    suspend fun getUserByUsername(username: String): User? = userRepository.findByUsername(username)

    suspend fun getUsersByIds(ids: Set<UserId>): List<User> =
        if (ids.isEmpty()) emptyList() else userRepository.findByIds(ids)

    suspend fun getDirectory(
        query: String? = null,
        status: UserStatus? = null,
        designation: Designation? = null,
        jurisdiction: String? = null,
        pageSize: Int = 20,
        page: Int = 0,
    ): UserDirectoryPageResponse = userRepository.findDirectory(
        query = query,
        status = status,
        designation = designation,
        jurisdiction = jurisdiction,
        pageSize = pageSize,
        page = page,
    )

    suspend fun getAccountMetadata(id: UserId): Triple<Long, Long, Boolean>? =
        userRepository.getAccountMetadata(id)

    suspend fun updateProfile(id: UserId, updatedProfile: UpdateProfileRequest) {
        val existingUser = userRepository.findById(id)
            ?: throw UserDomainError.UserNotFound(id)

        if (existingUser.isArchived()) {
            throw UserDomainError.ArchivedProfileLocked(id)
        }

        val addedContacts = updatedProfile.contact_numbers
            ?.filterNot { it in existingUser.profile.contactNumbers }
            .orEmpty()

        userRepository.upsertProfile(
            userId = id,
            firstNames = updatedProfile.first_names,
            familyName = updatedProfile.family_name,
            date_of_birth = updatedProfile.date_of_birth,
            ethnicity = updatedProfile.ethnicity,
            gender = updatedProfile.gender,
            is_disabled = updatedProfile.is_disabled,
            designation = updatedProfile.designation,
            sace_number = updatedProfile.sace_number,
            persal_number = updatedProfile.persal_number,
            jurisdiction = updatedProfile.jurisdiction,
            contacts = updatedProfile.contact_numbers,
            emails = updatedProfile.contact_emails,
        )

        val updated = userRepository.findById(id) ?: existingUser
        eventPublisher.publish(UserProfileUpdated(id, updated.fullName))
        eventRepository.append(
            type = "UserProfileUpdated",
            userId = id,
            summary = "Profile updated for ${updated.fullName}",
            detail = updated.profile.jurisdiction.jurisdiction,
        )

        for (contact in addedContacts) {
            eventPublisher.publish(UserContactAdded(id, contact))
            eventRepository.append(
                type = "UserContactAdded",
                userId = id,
                summary = "Contact number added for ${updated.fullName}",
                detail = contact.value,
            )
        }
    }

    suspend fun updateCredentials(
        id: UserId,
        updatedCredentials: UserCredentials,
        updatePasswordFlag: Boolean? = null,
    ) {
        validateCredentials(updatedCredentials, excludeUserId = id)
        userRepository.upsertAccount(
            id = id,
            username = updatedCredentials.username,
            email = updatedCredentials.email,
            updatePassword = updatePasswordFlag,
        )
        eventPublisher.publish(
            UserCredentialsUpdated(id, updatedCredentials.username, updatedCredentials.email.value),
        )
        eventRepository.append(
            type = "UserCredentialsUpdated",
            userId = id,
            summary = "Credentials updated for ${updatedCredentials.username}",
            detail = updatedCredentials.email.value,
        )
    }

    suspend fun updateUserStatus(id: UserId, status: UserStatus) {
        val existing = userRepository.findById(id) ?: throw UserDomainError.UserNotFound(id)
        if (existing.status == status) return

        userRepository.upsertAccount(id = id, status = status)
        eventPublisher.publish(UserStatusChanged(id, existing.status, status))
        eventRepository.append(
            type = "UserStatusChanged",
            userId = id,
            summary = "Account status changed from ${existing.status} to $status for ${existing.credentials.username}",
        )
    }

    suspend fun archiveUsers(ids: Set<UserId>): Int {
        if (ids.isEmpty()) return 0
        val count = userRepository.archiveAll(ids)
        if (count > 0) {
            eventPublisher.publish(UsersArchived(ids))
            eventRepository.append(
                type = "UsersArchived",
                userId = ids.first(),
                summary = "Archived $count account(s)",
            )
        }
        return count
    }

    suspend fun hardDeleteArchived(before: Instant): Int {
        val count = userRepository.hardDeleteArchived(before)
        if (count > 0) {
            eventPublisher.publish(ArchivedUsersDeleted(count))
            eventRepository.append(
                type = "ArchivedUsersDeleted",
                userId = UserId(),
                summary = "Permanently deleted $count archived account(s)",
            )
        }
        return count
    }

    suspend fun validateCredentials(credentials: UserCredentials, excludeUserId: UserId? = null) {
        require(credentials.username.isNotBlank()) { "Username cannot be blank." }
        require(credentials.username.length < 65) { "Username cannot exceed 64 characters." }
        userRepository.confirmUniqueCredentials(credentials, excludeUserId = excludeUserId)
    }
}
