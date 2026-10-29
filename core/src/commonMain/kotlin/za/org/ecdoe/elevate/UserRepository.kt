package za.org.ecdoe.elevate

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
    suspend fun findByStatus(page: Int = 0): List<User>


    //    command operation

    suspend fun upsertAccount(
        id: UserId?,
        username: String?,
        email: Email?,
        passwordHash: String?,
        status: UserStatus?,
        updatePassword: Boolean?,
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
    suspend fun archiveAll(id: Set<UserId>): Result<Int>
    suspend fun hardDeleteArchived(before: Instant): Result<Int>



    suspend fun getPasswordHash(id: UserId): String?
}