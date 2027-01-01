package za.org.ecdoe.elevate.data.repository

import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.anyFrom
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.less
import org.jetbrains.exposed.v1.core.neq
import org.jetbrains.exposed.v1.core.stringParam
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.jdbc.update
import za.org.ecdoe.elevate.Designation
import za.org.ecdoe.elevate.UserCredentials
import za.org.ecdoe.elevate.UserProfile
import za.org.ecdoe.elevate.UserStatus
import za.org.ecdoe.elevate.aggregate.User
import za.org.ecdoe.elevate.data.schema.tables.UserAccounts
import za.org.ecdoe.elevate.data.schema.tables.UserProfiles
import za.org.ecdoe.elevate.dto.UserDirectoryPageResponse
import za.org.ecdoe.elevate.throwable.UserDomainError
import za.org.ecdoe.elevate.value.Contact
import za.org.ecdoe.elevate.value.EducationJurisdiction
import za.org.ecdoe.elevate.value.Email
import za.org.ecdoe.elevate.value.Ethnicity
import za.org.ecdoe.elevate.value.Gender
import za.org.ecdoe.elevate.value.Jurisdiction
import za.org.ecdoe.elevate.value.UserId
import kotlin.time.Clock
import kotlin.time.Instant
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

internal class ExposedUserRepository(private val db: Database) : UserRepository {

    override suspend fun findById(id: UserId): User? = transaction(db) {
        (UserAccounts leftJoin UserProfiles).selectAll()
            .where { UserAccounts.id eq id.value }
            .singleOrNull()?.toUser()
    }

    override suspend fun findByEmail(email: Email): User? = transaction(db) {
        (UserAccounts leftJoin UserProfiles).selectAll()
            .where { UserAccounts.email eq email.value }
            .singleOrNull()?.toUser()
    }

    override suspend fun findByUsername(username: String): User? = transaction(db) {
        (UserAccounts leftJoin UserProfiles).selectAll()
            .where { UserAccounts.username eq username }
            .singleOrNull()?.toUser()
    }

    override suspend fun findByIds(ids: Set<UserId>): List<User> = transaction(db) {
        if (ids.isEmpty()) return@transaction emptyList()
        val uuids = ids.map { it.value }
        (UserAccounts leftJoin UserProfiles).selectAll()
            .where { UserAccounts.id inList uuids }
            .map { it.toUser() }
    }

    override suspend fun findByStatus(status: UserStatus, pageSize: Int, page: Int): List<User> =
        transaction(db) {
            (UserAccounts leftJoin UserProfiles).selectAll()
                .where { UserAccounts.status eq status }
                .limit(pageSize)
                .offset((page.coerceAtLeast(0) * pageSize).toLong())
                .map { it.toUser() }
        }

    override suspend fun findDirectory(
        query: String?,
        status: UserStatus?,
        designation: Designation?,
        jurisdiction: String?,
        pageSize: Int,
        page: Int,
    ): UserDirectoryPageResponse = transaction(db) {
        val base = (UserAccounts leftJoin UserProfiles).selectAll()
            .let { if (status != null) it.where { UserAccounts.status eq status } else it }
            .map { it.toUser() }

        val needle = query?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
        val jurFilter = jurisdiction?.trim()?.takeIf { it.isNotEmpty() }

        val filtered = base.filter { user ->
            val matchesDesignation = designation == null || user.profile.designation == designation
            val matchesJurisdiction = jurFilter == null || user.profile.jurisdiction.jurisdiction == jurFilter
            val matchesQuery = needle == null ||
                user.fullName.lowercase().contains(needle) ||
                user.credentials.username.lowercase().contains(needle) ||
                user.credentials.email.value.lowercase().contains(needle) ||
                (user.profile.saceNumber?.lowercase()?.contains(needle) == true) ||
                (user.profile.persalNumber?.lowercase()?.contains(needle) == true)
            matchesDesignation && matchesJurisdiction && matchesQuery
        }

        val safePageSize = pageSize.coerceIn(1, 100)
        val safePage = page.coerceAtLeast(0)
        val start = (safePage * safePageSize).coerceAtMost(filtered.size)
        val end = (start + safePageSize).coerceAtMost(filtered.size)

        UserDirectoryPageResponse(
            items = filtered.subList(start, end),
            total = filtered.size,
            page = safePage,
            page_size = safePageSize,
        )
    }

    override suspend fun getAccountMetadata(id: UserId): Triple<Long, Long, Boolean>? = transaction(db) {
        UserAccounts.selectAll()
            .where { UserAccounts.id eq id.value }
            .singleOrNull()
            ?.let {
                Triple(
                    it[UserAccounts.ts_created],
                    it[UserAccounts.ts_updated],
                    it[UserAccounts.update_password],
                )
            }
    }

    override suspend fun confirmUniqueCredentials(
        credentials: UserCredentials,
        excludeUserId: UserId?,
    ): UserCredentials {
        var usernameAppearances = 0L
        var emailAppearances = 0L

        transaction(db) {
            emailAppearances = UserAccounts.selectAll().where {
                val eqEmail = UserAccounts.email eq credentials.email.value
                if (excludeUserId != null) eqEmail and (UserAccounts.id neq excludeUserId.value) else eqEmail
            }.count() + UserProfiles.selectAll().where {
                val eqContactEmail = stringParam(credentials.email.value) eq anyFrom(UserProfiles.contact_emails)
                if (excludeUserId != null) eqContactEmail and (UserProfiles.id neq excludeUserId.value) else eqContactEmail
            }.count()

            usernameAppearances = UserAccounts.selectAll().where {
                val eqUser = UserAccounts.username eq credentials.username
                if (excludeUserId != null) eqUser and (UserAccounts.id neq excludeUserId.value) else eqUser
            }.count()
        }

        if (emailAppearances > 0L) throw UserDomainError.EmailAlreadyExists(credentials.email)
        if (usernameAppearances > 0L) throw UserDomainError.UsernameAlreadyExists(credentials.username)

        return credentials
    }

    @OptIn(ExperimentalUuidApi::class)
    override suspend fun upsertAccount(
        id: UserId?,
        username: String?,
        email: Email?,
        passwordHash: String?,
        status: UserStatus?,
        updatePassword: Boolean?,
    ): UserId = transaction(db) {
        val now = Clock.System.now().epochSeconds

        val updated = id?.let { uid ->
            UserAccounts.update({ UserAccounts.id eq uid.value }) { stmt ->
                email?.let { stmt[UserAccounts.email] = it.value }
                username?.let { stmt[UserAccounts.username] = it }
                passwordHash?.let { stmt[UserAccounts.hash] = it }
                status?.let { stmt[UserAccounts.status] = it }
                updatePassword?.let { stmt[UserAccounts.update_password] = it }
                stmt[UserAccounts.ts_updated] = now
            }
        } ?: 0

        if (updated > 0 && id != null) {
            id
        } else {
            require(email != null) { "Email is required when creating a new account." }
            require(username != null) { "Username is required when creating a new account." }
            require(passwordHash != null) { "Password hash is required when creating a new account." }

            val newUuid = id?.value ?: Uuid.generateV7()
            UserAccounts.insert {
                it[UserAccounts.id] = newUuid
                it[UserAccounts.email] = email.value
                it[UserAccounts.username] = username
                it[UserAccounts.hash] = passwordHash
                it[UserAccounts.status] = status ?: UserStatus.Active
                it[UserAccounts.update_password] = updatePassword ?: false
                it[UserAccounts.ts_created] = now
                it[UserAccounts.ts_updated] = now
            }
            UserId(newUuid)
        }
    }

    override suspend fun upsertProfile(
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
    ) {
        transaction(db) {
            require(UserAccounts.selectAll().where { UserAccounts.id eq userId.value }.count() > 0L) {
                "Attempting to create profile for an account that does not exist."
            }

            if (!sace_number.isNullOrBlank()) {
                val conflict = UserProfiles.selectAll().where {
                    (UserProfiles.sace_number eq sace_number) and (UserProfiles.id neq userId.value)
                }.count()
                if (conflict > 0L) throw UserDomainError.IdentifierAlreadyExists("SACE number", sace_number)
            }
            if (!persal_number.isNullOrBlank()) {
                val conflict = UserProfiles.selectAll().where {
                    (UserProfiles.persal_number eq persal_number) and (UserProfiles.id neq userId.value)
                }.count()
                if (conflict > 0L) throw UserDomainError.IdentifierAlreadyExists("PERSAL number", persal_number)
            }

            val updated = UserProfiles.update({ UserProfiles.id eq userId.value }) { stmt ->
                firstNames?.let { stmt[UserProfiles.first_names] = it }
                familyName?.let { stmt[UserProfiles.family_name] = it }
                date_of_birth?.let { stmt[UserProfiles.date_of_birth] = it }
                gender?.let { stmt[UserProfiles.gender] = it }
                ethnicity?.let { stmt[UserProfiles.ethnicity] = it }
                is_disabled?.let { stmt[UserProfiles.is_disabled] = it }
                designation?.let { stmt[UserProfiles.designation] = it.value }
                if (sace_number != null) stmt[UserProfiles.sace_number] = sace_number.ifBlank { null }
                if (persal_number != null) stmt[UserProfiles.persal_number] = persal_number.ifBlank { null }
                jurisdiction?.let { stmt[UserProfiles.jurisdiction] = it.jurisdiction }
                contacts?.let { stmt[UserProfiles.contact_numbers] = it.map { c -> c.value } }
                emails?.let { stmt[UserProfiles.contact_emails] = it.map { e -> e.value } }
            }

            if (updated == 0) {
                UserProfiles.insert { stmt ->
                    stmt[UserProfiles.id] = userId.value
                    stmt[UserProfiles.first_names] = firstNames ?: emptyList()
                    stmt[UserProfiles.family_name] = familyName ?: ""
                    stmt[UserProfiles.date_of_birth] = date_of_birth ?: Clock.System.now().epochSeconds
                    stmt[UserProfiles.gender] = gender ?: Gender.Other
                    stmt[UserProfiles.ethnicity] = ethnicity ?: Ethnicity.Other
                    stmt[UserProfiles.is_disabled] = is_disabled ?: false
                    stmt[UserProfiles.designation] = (designation ?: Designation.Unspecified).value
                    stmt[UserProfiles.sace_number] = sace_number?.ifBlank { null }
                    stmt[UserProfiles.persal_number] = persal_number?.ifBlank { null }
                    stmt[UserProfiles.jurisdiction] = jurisdiction?.jurisdiction
                    stmt[UserProfiles.contact_numbers] = contacts?.map { c -> c.value } ?: emptyList()
                    stmt[UserProfiles.contact_emails] = emails?.map { e -> e.value } ?: emptyList()
                }
            }

            UserAccounts.update({ UserAccounts.id eq userId.value }) {
                it[UserAccounts.ts_updated] = Clock.System.now().epochSeconds
            }
        }
    }

    override suspend fun archiveAll(id: Set<UserId>): Int {
        if (id.isEmpty()) return 0
        val uuids = id.map { it.value }
        return transaction(db) {
            UserAccounts.update({ UserAccounts.id inList uuids }) {
                it[UserAccounts.status] = UserStatus.Archived
                it[UserAccounts.ts_updated] = Clock.System.now().epochSeconds
            }
        }
    }

    override suspend fun hardDeleteArchived(before: Instant): Int {
        val cutoffEpoch = before.epochSeconds
        return transaction(db) {
            val archivedIds = UserAccounts.selectAll()
                .where { (UserAccounts.status eq UserStatus.Archived) and (UserAccounts.ts_updated less cutoffEpoch) }
                .map { it[UserAccounts.id] }

            if (archivedIds.isNotEmpty()) {
                UserAccounts.deleteWhere { UserAccounts.id inList archivedIds }
            } else 0
        }
    }

    private fun ResultRow.toUser(): User {
        val userId = UserId(this[UserAccounts.id].value)
        val credentials = UserCredentials(
            email = Email(this[UserAccounts.email]),
            username = this[UserAccounts.username],
        )
        val status = this[UserAccounts.status]
        val profile = if (this.getOrNull(UserProfiles.id) != null) {
            UserProfile(
                firstNames = this[UserProfiles.first_names],
                familyName = this[UserProfiles.family_name],
                dateOfBirth = this[UserProfiles.date_of_birth],
                ethnicity = this[UserProfiles.ethnicity],
                gender = this[UserProfiles.gender],
                isDisabled = this[UserProfiles.is_disabled],
                saceNumber = this[UserProfiles.sace_number],
                contactNumbers = this[UserProfiles.contact_numbers].map { Contact(it) },
                contactEmails = this[UserProfiles.contact_emails].map { Email(it) },
                jurisdiction = EducationJurisdiction.parse(this[UserProfiles.jurisdiction] ?: ""),
                designation = Designation.of(this[UserProfiles.designation]),
                persalNumber = this[UserProfiles.persal_number],
            )
        } else {
            UserProfile.default()
        }
        return User(id = userId, credentials = credentials, profile = profile, status = status)
    }

    companion object {
        fun parseJurisdiction(value: String): EducationJurisdiction = EducationJurisdiction.parse(value)
    }
}
