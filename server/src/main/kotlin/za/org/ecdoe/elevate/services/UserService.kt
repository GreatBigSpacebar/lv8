package za.org.ecdoe.elevate.services

import za.org.ecdoe.elevate.AccountLifecycle
import za.org.ecdoe.elevate.Designation
import za.org.ecdoe.elevate.UserCredentials
import za.org.ecdoe.elevate.UserProfile
import za.org.ecdoe.elevate.UserStatus
import za.org.ecdoe.elevate.VerificationStatus
import za.org.ecdoe.elevate.aggregate.User
import za.org.ecdoe.elevate.auth.Grant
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
import za.org.ecdoe.elevate.throwable.UserDomainError
import za.org.ecdoe.elevate.value.EcdoeGeography
import za.org.ecdoe.elevate.value.UserId
import kotlin.time.Instant

internal class UserService(
    private val userRepository: UserRepository,
    private val eventRepository: DomainEventRepository,
    private val eventPublisher: EventPublisher,
    private val authz: AuthorizationService,
    private val accountSecurityService: AccountSecurityService,
) {
    suspend fun getUserById(actor: UserId, id: UserId): User? {
        val target = userRepository.findById(id) ?: return null
        authz.requirePermission(actor, Grant.UserRead, authz.targetForUser(target))
        return if (authz.canSeeSensitiveFields(actor, target)) {
            target
        } else {
            target.copy(profile = target.profile.redactedForNonPrivilegedViewer())
        }
    }

    suspend fun getDirectory(
        actor: UserId,
        query: String? = null,
        status: UserStatus? = null,
        designation: Designation? = null,
        jurisdiction: String? = null,
        pageSize: Int = 20,
        page: Int = 0,
    ): UserDirectoryPageResponse {
        val pageRes = userRepository.findDirectory(
            query = query,
            status = status,
            designation = designation,
            jurisdiction = jurisdiction,
            pageSize = 1000,
            page = 0,
        )
        // Filter directory results strictly to users the actor has `user.read` scope over
        val visible = pageRes.items.filter { user ->
            authz.hasPermission(actor, Grant.UserRead, authz.targetForUser(user))
        }.map { user ->
            if (authz.canSeeSensitiveFields(actor, user)) user
            else user.copy(profile = user.profile.redactedForNonPrivilegedViewer())
        }

        val safePageSize = pageSize.coerceIn(1, 100)
        val safePage = page.coerceAtLeast(0)
        val start = (safePage * safePageSize).coerceAtMost(visible.size)
        val end = (start + safePageSize).coerceAtMost(visible.size)
        return UserDirectoryPageResponse(visible.subList(start, end), visible.size, safePage, safePageSize)
    }

    suspend fun getAccountMetadata(id: UserId): Triple<Long, Long, Boolean>? =
        userRepository.getAccountMetadata(id)

    suspend fun updateProfile(actor: UserId, id: UserId, updatedProfile: UpdateProfileRequest) {
        val existingUser = userRepository.findById(id) ?: throw UserDomainError.UserNotFound(id)
        authz.requirePermission(actor, Grant.UserWrite, authz.targetForUser(existingUser))

        if (existingUser.isArchived()) {
            throw UserDomainError.ArchivedProfileLocked(id)
        }

        updatedProfile.first_names?.forEach { name ->
            require(name.trim().length <= UserProfile.FirstNameMaxLength) {
                "First name '$name' exceeds ${UserProfile.FirstNameMaxLength} characters."
            }
        }
        updatedProfile.family_name?.let { fam ->
            require(fam.trim().length <= UserProfile.FamilyNameMaxLength) {
                "Family name exceeds ${UserProfile.FamilyNameMaxLength} characters."
            }
        }
        updatedProfile.school_emis?.takeIf { it.isNotBlank() }?.let { emis ->
            require(EcdoeGeography.findSchoolByEmis(emis) != null) {
                "Unknown school EMIS number: $emis"
            }
        }

        // Changing SACE/PERSAL resets its verification state back to Pending
        val nextSaceVer = if (updatedProfile.sace_number != null &&
            updatedProfile.sace_number != existingUser.profile.saceNumber
        ) {
            if (updatedProfile.sace_number.isBlank()) VerificationStatus.Unverified else VerificationStatus.Pending
        } else null
        val nextPersalVer = if (updatedProfile.persal_number != null &&
            updatedProfile.persal_number != existingUser.profile.persalNumber
        ) {
            if (updatedProfile.persal_number.isBlank()) VerificationStatus.Unverified else VerificationStatus.Pending
        } else null

        val addedContacts = updatedProfile.contact_numbers
            ?.filterNot { it in existingUser.profile.contactNumbers }
            .orEmpty()

        userRepository.upsertProfile(
            userId = id,
            firstNames = updatedProfile.first_names?.map { it.trim() },
            familyName = updatedProfile.family_name?.trim(),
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
            school_emis = updatedProfile.school_emis,
            sace_verification = nextSaceVer,
            persal_verification = nextPersalVer,
        )

        val updated = userRepository.findById(id) ?: existingUser
        eventPublisher.publish(UserProfileUpdated(id, updated.fullName))
        eventRepository.append(
            type = "UserProfileUpdated",
            userId = id,
            summary = "Profile updated for ${updated.fullName}",
            detail = updated.profile.jurisdiction.jurisdiction,
        )
        authz.recordAudit(actor, "user.profile_updated", "user", id.toString())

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

    suspend fun reviewIdentifierVerification(
        actor: UserId,
        targetId: UserId,
        field: String,
        status: VerificationStatus,
        reason: String?,
    ) {
        val target = userRepository.findById(targetId) ?: throw UserDomainError.UserNotFound(targetId)
        authz.requirePermission(actor, Grant.VerificationReview, authz.targetForUser(target))
        when (field.lowercase()) {
            "sace" -> userRepository.upsertProfile(
                targetId, null, null, null, null, null, null, null, null, null, null, null, null,
                sace_verification = status,
            )
            "persal" -> userRepository.upsertProfile(
                targetId, null, null, null, null, null, null, null, null, null, null, null, null,
                persal_verification = status,
            )
            else -> throw IllegalArgumentException("Field must be 'sace' or 'persal'.")
        }
        authz.recordAudit(
            actor,
            "user.identifier_verification_updated",
            "user",
            targetId.toString(),
            reason = reason,
            detail = "field=$field, status=${status.name}",
        )
    }

    suspend fun updateCredentials(
        actor: UserId,
        id: UserId,
        updatedCredentials: UserCredentials,
        updatePasswordFlag: Boolean? = null,
    ) {
        val existing = userRepository.findById(id) ?: throw UserDomainError.UserNotFound(id)
        authz.requirePermission(actor, Grant.UserWrite, authz.targetForUser(existing))
        require(updatedCredentials.username.isNotBlank() && updatedCredentials.username.length <= 64) {
            "Username must be 1–64 characters."
        }
        userRepository.confirmUniqueCredentials(updatedCredentials, excludeUserId = id)
        userRepository.upsertAccount(
            id = id,
            username = updatedCredentials.username,
            email = updatedCredentials.email,
            updatePassword = updatePasswordFlag,
        )
        eventPublisher.publish(
            UserCredentialsUpdated(id, updatedCredentials.username, updatedCredentials.email.value),
        )
        authz.recordAudit(actor, "user.credentials_updated", "user", id.toString())
    }

    suspend fun updateUserStatus(actor: UserId, id: UserId, status: UserStatus, reason: String? = null) {
        val existing = userRepository.findById(id) ?: throw UserDomainError.UserNotFound(id)
        authz.requirePermission(actor, Grant.UserStatus, authz.targetForUser(existing))
        if (existing.status == status) return

        if (!AccountLifecycle.canTransition(existing.status, status)) {
            throw UserDomainError.InvalidTransition(existing.status, status)
        }

        userRepository.upsertAccount(id = id, status = status)
        if (status == UserStatus.Locked || status == UserStatus.Suspended || status == UserStatus.Deleted) {
            accountSecurityService.revokeSessions(actor, id, "Status changed to $status")
        }
        eventPublisher.publish(UserStatusChanged(id, existing.status, status))
        eventRepository.append(
            type = "UserStatusChanged",
            userId = id,
            summary = "Account status changed from ${existing.status} to $status for ${existing.credentials.username}",
        )
        authz.recordAudit(
            actor,
            "user.status_changed",
            "user",
            id.toString(),
            reason = reason,
            detail = "from=${existing.status.name}, to=${status.name}",
        )
    }

    suspend fun archiveUsers(actor: UserId, ids: Set<UserId>, reason: String? = null): Int {
        if (ids.isEmpty()) return 0
        for (uid in ids) {
            val user = userRepository.findById(uid) ?: continue
            authz.requirePermission(actor, Grant.UserArchive, authz.targetForUser(user))
        }
        val count = userRepository.archiveAll(ids)
        if (count > 0) {
            eventPublisher.publish(UsersArchived(ids))
            eventRepository.append(
                type = "UsersArchived",
                userId = ids.first(),
                summary = "Archived $count account(s)",
            )
            authz.recordAudit(actor, "user.bulk_archived", "user", ids.joinToString(","), reason = reason, detail = "count=$count")
        }
        return count
    }

    suspend fun hardDeleteArchived(actor: UserId, before: Instant, reason: String? = null): Int {
        authz.requirePermission(actor, Grant.UserPurge, za.org.ecdoe.elevate.auth.PermissionTarget())
        val deletedIds = userRepository.hardDeleteArchived(before)
        for (uid in deletedIds) {
            accountSecurityService.queuePurgedAccount(uid)
        }
        if (deletedIds.isNotEmpty()) {
            eventPublisher.publish(ArchivedUsersDeleted(deletedIds.size))
            eventRepository.append(
                type = "ArchivedUsersDeleted",
                userId = deletedIds.first(),
                summary = "Permanently deleted ${deletedIds.size} archived account(s)",
            )
            authz.recordAudit(
                actor,
                "user.purged_archived",
                "user",
                "bulk",
                reason = reason,
                detail = "count=${deletedIds.size}, retention_days=120",
            )
        }
        return deletedIds.size
    }
}
