package za.org.ecdoe.elevate.data.repository

import za.org.ecdoe.elevate.Designation
import za.org.ecdoe.elevate.UserCredentials
import za.org.ecdoe.elevate.UserStatus
import za.org.ecdoe.elevate.aggregate.User
import za.org.ecdoe.elevate.value.Contact
import za.org.ecdoe.elevate.value.Email
import za.org.ecdoe.elevate.value.Ethnicity
import za.org.ecdoe.elevate.value.Gender
import za.org.ecdoe.elevate.value.Jurisdiction
import za.org.ecdoe.elevate.value.UserId
import kotlin.time.Instant

interface UserRepository {
    //    single item lookup
    suspend fun findById(id: UserId): User?
    suspend fun findByEmail(email: Email): User?
    suspend fun findByUsername(username: String): User?

    //    batch lookup
    suspend fun findByIds(ids: Set<UserId>): List<User>
    suspend fun findByStatus(status: UserStatus, pageSize: Int, page: Int = 0): List<User>
    //    validation

//    @Deprecated("Moved to AuthRepository")
//    suspend fun getPasswordHash(id: UserId): String?

    @Throws(IllegalArgumentException::class)
    suspend fun confirmUniqueCredentials(credentials: UserCredentials): UserCredentials

    //    command operation

    suspend fun upsertAccount(
        id: UserId? = null,
        username: String? = null,
        email: Email? = null,
        passwordHash: String? = null,
        status: UserStatus? = null,
        updatePassword: Boolean? = null,
    )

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
        emails: List<Email>?
    )

    //    lifecycle management
    suspend fun archiveAll(id: Set<UserId>): Int
    suspend fun hardDeleteArchived(before: Instant): Int


}