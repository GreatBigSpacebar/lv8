package za.org.ecdoe.elevate.data.repository

import za.org.ecdoe.elevate.Designation
import za.org.ecdoe.elevate.UserCredentials
import za.org.ecdoe.elevate.UserStatus
import za.org.ecdoe.elevate.VerificationStatus
import za.org.ecdoe.elevate.aggregate.User
import za.org.ecdoe.elevate.dto.UserDirectoryPageResponse
import za.org.ecdoe.elevate.value.Contact
import za.org.ecdoe.elevate.value.Email
import za.org.ecdoe.elevate.value.Ethnicity
import za.org.ecdoe.elevate.value.Gender
import za.org.ecdoe.elevate.value.Jurisdiction
import za.org.ecdoe.elevate.value.UserId
import kotlin.time.Instant

interface UserRepository {
    suspend fun findById(id: UserId): User?
    suspend fun findByEmail(email: Email): User?
    suspend fun findByUsername(username: String): User?

    suspend fun findByIds(ids: Set<UserId>): List<User>
    suspend fun findByStatus(status: UserStatus, pageSize: Int, page: Int = 0): List<User>
    suspend fun findDirectory(
        query: String? = null,
        status: UserStatus? = null,
        designation: Designation? = null,
        jurisdiction: String? = null,
        pageSize: Int = 20,
        page: Int = 0,
    ): UserDirectoryPageResponse

    suspend fun getAccountMetadata(id: UserId): Triple<Long, Long, Boolean>?

    @Throws(IllegalArgumentException::class)
    suspend fun confirmUniqueCredentials(credentials: UserCredentials, excludeUserId: UserId? = null): UserCredentials

    suspend fun upsertAccount(
        id: UserId? = null,
        username: String? = null,
        email: Email? = null,
        passwordHash: String? = null,
        status: UserStatus? = null,
        updatePassword: Boolean? = null,
    ): UserId

    suspend fun upsertProfile(
        userId: UserId,
        firstNames: List<String>?,
        familyName: String?,
        date_of_birth: Long?,
        ethnicity: Ethnicity?,
        gender: Gender?,
        is_disabled: Boolean?,
        designation: Designation?,
        sace_number: String?,
        persal_number: String?,
        jurisdiction: Jurisdiction?,
        contacts: List<Contact>?,
        emails: List<Email>?,
        school_emis: String? = null,
        sace_verification: VerificationStatus? = null,
        persal_verification: VerificationStatus? = null,
    )

    /** Atomic transactional signup creating both account and profile together. */
    suspend fun createAccountWithProfile(
        username: String,
        email: Email,
        passwordHash: String,
        firstNames: List<String>,
        familyName: String,
        designation: Designation,
        jurisdiction: Jurisdiction,
        schoolEmis: String?,
    ): UserId

    suspend fun archiveAll(id: Set<UserId>): Int
    suspend fun hardDeleteArchived(before: Instant): List<UserId>
}
