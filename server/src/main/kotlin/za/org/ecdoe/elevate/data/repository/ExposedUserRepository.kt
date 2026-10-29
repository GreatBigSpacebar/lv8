package za.org.ecdoe.elevate.data.repository

import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.less
import org.jetbrains.exposed.v1.core.neq
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.jdbc.update
import org.koin.core.component.KoinComponent
import za.org.ecdoe.elevate.Designation
import za.org.ecdoe.elevate.value.Ethnicity
import za.org.ecdoe.elevate.UserCredentials
import za.org.ecdoe.elevate.UserProfile
import za.org.ecdoe.elevate.UserRepository
import za.org.ecdoe.elevate.UserStatus
import za.org.ecdoe.elevate.aggregate.User
import za.org.ecdoe.elevate.data.schema.tables.UserAccounts
import za.org.ecdoe.elevate.data.schema.tables.UserProfiles
import za.org.ecdoe.elevate.value.Contact
import za.org.ecdoe.elevate.value.EducationJurisdiction
import za.org.ecdoe.elevate.value.Email
import za.org.ecdoe.elevate.value.Gender
import za.org.ecdoe.elevate.value.Jurisdiction
import za.org.ecdoe.elevate.value.UserId
import kotlin.time.Clock
import kotlin.time.Instant

class ExposedUserRepository(private val db: Database) : UserRepository, KoinComponent {


    override suspend fun findById(id: UserId): User? = transaction(db) {
        (UserAccounts leftJoin UserProfiles)
            .selectAll()
            .where { UserAccounts.id eq id.value }
            .singleOrNull()
            ?.toUser()
    }

    override suspend fun findByEmail(email: Email): User? = transaction(db) {
        (UserAccounts leftJoin UserProfiles)
            .selectAll()
            .where { UserAccounts.email eq email.value }
            .singleOrNull()
            ?.toUser()
    }

    override suspend fun findByUsername(username: String): User? = transaction(db) {
        (UserAccounts leftJoin UserProfiles)
            .selectAll()
            .where { UserAccounts.username eq username }
            .singleOrNull()
            ?.toUser()
    }

    override suspend fun findByIds(ids: Set<UserId>): List<User> = transaction(db) {
        if (ids.isEmpty()) return@transaction emptyList()
        val uuids = ids.map { it.value }
        (UserAccounts leftJoin UserProfiles)
            .selectAll()
            .where { UserAccounts.id inList uuids }
            .map { it.toUser() }
    }

    override suspend fun findByStatus(page: Int): List<User> = transaction(db) {
        val pageSize = 20
        val offset = (page.coerceAtLeast(0) * pageSize).toLong()
        (UserAccounts leftJoin UserProfiles)
            .selectAll()
            .where { UserAccounts.status neq UserStatus.Deleted }
            .limit(pageSize)
            .offset(offset)
            .map { it.toUser() }
    }

    override suspend fun upsertAccount(
        uid: UserId?,
        username: String?,
        email: Email?,
        passwordHash: String?,
        status: UserStatus?,
        updatePassword: Boolean?,
    ) {

        transaction(db) {
            val now = Clock.System.now().epochSeconds

            val updated =
                uid?.let { uid ->
                    UserAccounts.update({ UserAccounts.id eq uid.value }) {

                        email?.let { email ->
                            it[UserAccounts.email] = email.value
                        }
                        username?.let { uname ->
                            it[UserAccounts.username] = uname
                        }
                        passwordHash?.let { hash ->
                            it[UserAccounts.hash] = hash
                        }
                        status?.let { new_status ->
                            it[UserAccounts.status] = new_status
                        }
                        updatePassword?.let { require_update ->
                            it[UserAccounts.update_password] = require_update
                        }

                        it[UserAccounts.ts_updated] = now
                    }
                } ?: 0

            if (updated == 0) {
                UserAccounts.insert {
                    require(email != null)
                    require(username != null)
                    require(passwordHash != null)
                    require(status != null)
                    it[UserAccounts.email] = email.value
                    it[UserAccounts.username] = username
                    it[UserAccounts.hash] = passwordHash
                    it[UserAccounts.status] = status

                }
            }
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
        emails: List<Email>?
    ) {

        val updated =
                UserProfiles.update({ UserProfiles.id eq userId.value }) { statement ->


                    firstNames?.let { statement[UserProfiles.first_names] = it }
                    familyName?.let { statement[UserProfiles.family_name] = it }
                    date_of_birth?.let { statement[UserProfiles.date_of_birth] = it }

                    gender?.let { statement[UserProfiles.gender] = it }
                    ethnicity?.let { statement[UserProfiles.ethnicity] = it }
                    is_disabled?.let { statement[UserProfiles.is_disabled] = it }

                    designation?.let { statement[UserProfiles.designation] = it.value }
                    sace_number?.let { statement[UserProfiles.sace_number] = it }
                    persal_number?.also { statement[UserProfiles.persal_number] = it }
                    jurisdiction?.let { statement[UserProfiles.jurisdiction] = it.jurisdiction }

                    contacts?.let {
                        statement[UserProfiles.contact_numbers] = it.map { c -> c.value }
                    }

                    emails?.let {
                        statement[UserProfiles.contact_emails] = it.map { e -> e.value }
                    }
                }

        if (updated == 0) {

            require(firstNames != null)
            require(familyName != null)
            require(date_of_birth != null)

            require(ethnicity != null)
            require(gender != null)
            require(is_disabled != null)

            require(designation != null)
            require(sace_number != null)
            require(persal_number != null)
            require(jurisdiction != null)


            UserProfiles.insert { statement ->
                firstNames.let { statement[UserProfiles.first_names] = it }
                familyName.let { statement[UserProfiles.family_name] = it }
                date_of_birth.let { statement[UserProfiles.date_of_birth] = it }

                gender?.let { statement[UserProfiles.gender] = it }
                ethnicity?.let { statement[UserProfiles.ethnicity] = it }
                is_disabled?.let { statement[UserProfiles.is_disabled] = it }

                designation?.let { statement[UserProfiles.designation] = it.value }
                sace_number?.let { statement[UserProfiles.sace_number] = it }
                persal_number?.let { statement[UserProfiles.persal_number] = it }
                jurisdiction?.let { statement[UserProfiles.jurisdiction] = it.jurisdiction }

                contacts?.let {
                    statement[UserProfiles.contact_numbers] = it.map { c -> c.value }
                }

                emails?.let {
                    statement[UserProfiles.contact_emails] = it.map { e -> e.value }
                }
            }
        }
    }

    override suspend fun getPasswordHash(id: UserId): String? {
        return transaction(db) {
            UserAccounts
                .selectAll()
                .where { UserAccounts.id eq id.value }
                .singleOrNull()
                ?.get(UserAccounts.hash)
        }
    }

    override suspend fun archiveAll(id: Set<UserId>): Result<Int> = runCatching {
        if (id.isEmpty()) return@runCatching 0
        val uuids = id.map { it.value }
        val count = transaction(db) {
            UserAccounts.update({ UserAccounts.id inList uuids }) {
                it[UserAccounts.status] = UserStatus.Archived
                it[UserAccounts.ts_updated] = Clock.System.now().epochSeconds
            }
        }
        count
    }

    override suspend fun hardDeleteArchived(before: Instant): Result<Int> = runCatching {
        val cutoffEpoch = before.epochSeconds
        transaction(db) {
            val archivedIds = UserAccounts
                .selectAll()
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
            username = this[UserAccounts.username]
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
                saceNumber = this[UserProfiles.sace_number] ?: "",
                contactNumbers = this[UserProfiles.contact_numbers].map { Contact(it) },
                contactEmails = this[UserProfiles.contact_emails].map { Email(it) },
                jurisdiction = parseJurisdiction(this[UserProfiles.jurisdiction] ?: "")
            )
        } else {
            UserProfile()
        }

        return User(
            id = userId,
            credentials = credentials,
            profile = profile,
            status = status
        )
    }

    private fun parseJurisdiction(value: String): EducationJurisdiction = when (value) {
        EducationJurisdiction.Unspecified.jurisdiction, "" -> EducationJurisdiction.Unspecified
        EducationJurisdiction.HeadOffice.jurisdiction -> EducationJurisdiction.HeadOffice
        EducationJurisdiction.District.ANE.jurisdiction -> EducationJurisdiction.District.ANE
        EducationJurisdiction.District.ANW.jurisdiction -> EducationJurisdiction.District.ANW
        EducationJurisdiction.District.AME.jurisdiction -> EducationJurisdiction.District.AME
        EducationJurisdiction.District.AMW.jurisdiction -> EducationJurisdiction.District.AMW
        EducationJurisdiction.District.BCM.jurisdiction -> EducationJurisdiction.District.BCM
        EducationJurisdiction.District.CHE.jurisdiction -> EducationJurisdiction.District.CHE
        EducationJurisdiction.District.CHW.jurisdiction -> EducationJurisdiction.District.CHW
        EducationJurisdiction.District.NMB.jurisdiction -> EducationJurisdiction.District.NMB
        EducationJurisdiction.District.JG.jurisdiction -> EducationJurisdiction.District.JG
        EducationJurisdiction.District.SB.jurisdiction -> EducationJurisdiction.District.SB
        EducationJurisdiction.District.ORTI.jurisdiction -> EducationJurisdiction.District.ORTI
        EducationJurisdiction.District.ORTC.jurisdiction -> EducationJurisdiction.District.ORTC
        else -> EducationJurisdiction.CircuitManagementCenter(value)
    }
}
