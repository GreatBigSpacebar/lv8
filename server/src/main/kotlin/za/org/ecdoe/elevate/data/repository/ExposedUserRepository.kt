package za.org.ecdoe.elevate.data.repository

import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.anyFrom
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.less
import org.jetbrains.exposed.v1.core.stringParam
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.jdbc.update
import org.koin.core.component.KoinComponent
import za.org.ecdoe.elevate.Designation
import za.org.ecdoe.elevate.UserCredentials
import za.org.ecdoe.elevate.UserProfile
import za.org.ecdoe.elevate.UserStatus
import za.org.ecdoe.elevate.aggregate.User
import za.org.ecdoe.elevate.data.schema.tables.UserAccounts
import za.org.ecdoe.elevate.data.schema.tables.UserProfiles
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
/**
 * Exposed ORM implementation of the [UserRepository] interface.
 *
 * This class provides database access and persistence operations for user accounts
 * and profile details using JetBrains Exposed framework over JDBC.
 *
 * It manages two joined underlying tables:
 * - [UserAccounts]: Authentication credentials, password hash, status, and account timestamps.
 * - [UserProfiles]: Personal identity, demographic, designation, jurisdiction, and contact records.
 *
 * All operations interacting with the database are executed within explicit Exposed [transaction] blocks.
 *
 * @property db The Exposed [Database] instance where SQL operations are executed.
 */
internal class ExposedUserRepository(private val db: Database) : UserRepository, KoinComponent {

    /**
     * Retrieves a complete [User] domain aggregate by its unique [UserId].
     *
     * Performs a left join between [UserAccounts] and [UserProfiles] tables to fetch
     * both account and profile metadata in a single SQL query.
     *
     * @param id The unique [UserId] of the target user.
     * @return The matched [User] domain object, or `null` if no account exists with the specified ID.
     */
    override suspend fun findById(id: UserId): User? = transaction(db) {
        (UserAccounts leftJoin UserProfiles)
            .selectAll()
            .where { UserAccounts.id eq id.value }
            .singleOrNull()
            ?.toUser()
    }

    /**
     * Retrieves a [User] domain aggregate by primary account [Email].
     *
     * Performs a left join search matching [UserAccounts.email].
     *
     * @param email The primary account [Email] address to search for.
     * @return The matched [User], or `null` if no user account matches the email.
     */
    override suspend fun findByEmail(email: Email): User? = transaction(db) {
        (UserAccounts leftJoin UserProfiles)
            .selectAll()
            .where { UserAccounts.email eq email.value }
            .singleOrNull()
            ?.toUser()
    }

    /**
     * Retrieves a [User] domain aggregate by unique account username.
     *
     * Performs a left join search matching [UserAccounts.username].
     *
     * @param username The exact username string to look up.
     * @return The matched [User], or `null` if no user account matches the username.
     */
    override suspend fun findByUsername(username: String): User? = transaction(db) {
        (UserAccounts leftJoin UserProfiles)
            .selectAll()
            .where { UserAccounts.username eq username }
            .singleOrNull()
            ?.toUser()
    }

    /**
     * Retrieves a list of [User] aggregates matching a set of [UserId]s in a batch query.
     *
     * Returns an empty list immediately if [ids] is empty to prevent unnecessary SQL execution.
     *
     * @param ids Set of unique [UserId] identifiers to query.
     * @return List of matching [User] domain objects found in the database.
     */
    override suspend fun findByIds(ids: Set<UserId>): List<User> = transaction(db) {
        if (ids.isEmpty()) return@transaction emptyList()
        val uuids = ids.map { it.value }
        (UserAccounts leftJoin UserProfiles)
            .selectAll()
            .where { UserAccounts.id inList uuids }
            .map { it.toUser() }
    }

    /**
     * Queries users by their lifecycle [UserStatus] with offset-based pagination support.
     *
     * @param status The target [UserStatus] filter (e.g. [UserStatus.Active], [UserStatus.Archived]).
     * @param pageSize Maximum number of records to return per page.
     * @param page Zero-based page index (defaults to `0`).
     * @return List of [User] aggregates matching the status filter for the requested page segment.
     */
    override suspend fun findByStatus(status: UserStatus, pageSize: Int, page: Int): List<User> =
        transaction(db) {
            (UserAccounts leftJoin UserProfiles)
                .selectAll()
                .where { UserAccounts.status eq status }
                .limit(pageSize)
                .offset((page.coerceAtLeast(0) * pageSize).toLong())
                .map { it.toUser() }
        }

    /**
     * Validates that the provided [UserCredentials] (username and email) do not conflict with existing records.
     *
     * Checks both primary account emails ([UserAccounts.email]), secondary contact emails ([UserProfiles.contact_emails]),
     * and account usernames ([UserAccounts.username]).
     *
     * @param credentials The [UserCredentials] containing username and email to validate.
     * @return The validated [credentials] instance if unique.
     * @throws IllegalArgumentException If either the email address or username already exists in the database.
     */
    @Throws(IllegalArgumentException::class)
    override suspend fun confirmUniqueCredentials(credentials: UserCredentials): UserCredentials {
        var usernameAppearances: Long = 0
        var emailAppearances: Long = 0
        transaction(db) {
            emailAppearances = UserAccounts.selectAll().where {
                UserAccounts.email eq credentials.email.value
            }.count() + UserProfiles.selectAll().where {
                stringParam(credentials.email.value) eq anyFrom(UserProfiles.contact_emails)
            }.count()

            usernameAppearances = UserAccounts.selectAll().where {
                UserAccounts.username eq credentials.username
            }.count()
        }

        require(emailAppearances == 0L) { "The email address provided already exists" }
        require(usernameAppearances == 0L) { "The username provided already exists" }

        return credentials
    }

    /**
     * Creates or updates a record in the [UserAccounts] database table.
     *
     * If an [id] is provided and an existing account is updated, only non-null parameters supplied
     * are overwritten. If no existing row is updated (or [id] is null), a new user account row is inserted.
     *
     * @param id Optional [UserId] of the target account. If provided and found, an update is performed.
     * @param username Account login username. Required when creating a new record.
     * @param email Primary account [Email]. Required when creating a new record.
     * @param passwordHash Secure hashed password string. Required when creating a new record.
     * @param status Account lifecycle [UserStatus]. Required when creating a new record.
     * @param updatePassword Optional flag indicating if password reset is forced on next sign in.
     * @throws IllegalArgumentException If mandatory parameters are missing during account insertion.
     */
    @OptIn(ExperimentalUuidApi::class)
    override suspend fun upsertAccount(
        id: UserId?,
        username: String?,
        email: Email?,
        passwordHash: String?,
        status: UserStatus?,
        updatePassword: Boolean?,
    ) {
        transaction(db) {
            val now = Clock.System.now().epochSeconds

            val updated = id?.let { uid ->
                UserAccounts.update({ UserAccounts.id eq uid.value }) { updateStatement ->

                    email?.let {
                        updateStatement[UserAccounts.email] = it.value
                    }
                    username?.let {
                        updateStatement[UserAccounts.username] = it
                    }
                    passwordHash?.let {
                        updateStatement[UserAccounts.hash] = it
                    }
                    status?.let {
                        updateStatement[UserAccounts.status] = it
                    }
                    updatePassword?.let {
                        updateStatement[UserAccounts.update_password] = it
                    }

                    updateStatement[UserAccounts.ts_updated] = now
                }
            } ?: 0

            if (updated == 0) {
                UserAccounts.insert {

                    require(email != null)
                    require(username != null)
                    require(passwordHash != null)
                    require(status != null)
                    it[UserAccounts.id] = id?.value ?: Uuid.generateV7()
                    it[UserAccounts.email] = email.value
                    it[UserAccounts.username] = username
                    it[UserAccounts.hash] = passwordHash
                    it[UserAccounts.status] = status

                }
            }
        }
    }

    /**
     * Creates or updates a personal profile record in the [UserProfiles] table for the given user.
     *
     * Verifies that a corresponding [UserAccounts] row exists before performing updates or inserts.
     *
     * @param userId The [UserId] linking the profile to its account.
     * @param firstNames List of first/given names.
     * @param familyName Family name or surname.
     * @param date_of_birth Epoch timestamp in milliseconds for date of birth.
     * @param ethnicity Demographic [Ethnicity] classification.
     * @param gender [Gender] identification.
     * @param is_disabled Registered disability status flag.
     * @param designation Professional role [Designation].
     * @param sace_number South African Council for Educators registration number.
     * @param persal_number PERSAL government employee salary number.
     * @param jurisdiction Educational administrative [Jurisdiction] area.
     * @param contacts List of telephone contact numbers.
     * @param emails List of secondary contact email addresses.
     * @throws IllegalArgumentException If the target user account does not exist or required fields are omitted on insert.
     */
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
        transaction(db) {

            require(UserAccounts.selectAll().where { UserAccounts.id eq userId.value }
                .count() > 0L) { "Attempting to create profile for an account that does not exist. [@param: `userId`]" }

            val updated = UserProfiles.update({ UserProfiles.id eq userId.value }) { statement ->
                statement[UserProfiles.id] = userId.value
                firstNames?.let { statement[UserProfiles.first_names] = it }
                familyName?.let { statement[UserProfiles.family_name] = it }
                date_of_birth?.let { statement[UserProfiles.date_of_birth] = it }
                gender?.let { statement[UserProfiles.gender] = it }
                ethnicity?.let { statement[UserProfiles.ethnicity] = it }
                is_disabled?.let { statement[UserProfiles.is_disabled] = it }
                designation?.let { statement[UserProfiles.designation] = it.value }
                sace_number?.let { statement[UserProfiles.sace_number] = it }
                persal_number?.let { statement[UserProfiles.persal_number] = it }
                jurisdiction?.let { statement[UserProfiles.jurisdiction] = it.jurisdiction }
                contacts?.let { statement[UserProfiles.contact_numbers] = it.map { c -> c.value } }
                emails?.let { statement[UserProfiles.contact_emails] = it.map { e -> e.value } }
            }

            if (updated == 0) {
                require(firstNames != null) { "First names are required when creating a new profile." }
                require(familyName != null) { "Family name is required when creating a new profile." }
                require(date_of_birth != null) { "Date of birth is required when creating a new profile." }
                require(ethnicity != null) { "Ethnicity is required when creating a new profile." }
                require(gender != null) { "Gender is required when creating a new profile." }
                require(is_disabled != null) { "Disability status is required when creating a new profile." }
                require(designation != null) { "Designation is required when creating a new profile." }
                require(sace_number != null) { "SACE number is required when creating a new profile." }
                require(persal_number != null) { "PERSAL number is required when creating a new profile." }
                require(jurisdiction != null) { "Jurisdiction is required when creating a new profile." }

                UserProfiles.insert { statement ->
                    statement[UserProfiles.id] = userId.value
                    statement[UserProfiles.first_names] = firstNames
                    statement[UserProfiles.family_name] = familyName
                    statement[UserProfiles.date_of_birth] = date_of_birth
                    statement[UserProfiles.gender] = gender
                    statement[UserProfiles.ethnicity] = ethnicity
                    statement[UserProfiles.is_disabled] = is_disabled
                    statement[UserProfiles.designation] = designation.value
                    statement[UserProfiles.sace_number] = sace_number
                    statement[UserProfiles.persal_number] = persal_number
                    statement[UserProfiles.jurisdiction] = jurisdiction.jurisdiction
                    contacts?.let { statement[UserProfiles.contact_numbers] = it.map { c -> c.value } }
                    emails?.let { statement[UserProfiles.contact_emails] = it.map { e -> e.value } }
                }
            }
        }
    }

    /**
     * Retrieves the stored password hash string for a user by [UserId].
     *
     * @param id The [UserId] of the user account.
     * @return The password hash string, or `null` if no account is found.
     */
    override suspend fun getPasswordHash(id: UserId): String? {
        return transaction(db) {
            UserAccounts.selectAll()
                .where { UserAccounts.id eq id.value }
                .singleOrNull()
                ?.get(UserAccounts.hash)
        }
    }

    /**
     * Bulk updates account status to [UserStatus.Archived] for a set of user IDs.
     *
     * Sets `ts_updated` to current system epoch time.
     *
     * @param id Set of [UserId]s to archive.
     * @return The total number of user records modified in the database.
     */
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

    /**
     * Permanently deletes archived user accounts updated prior to a specified timestamp cutoff.
     *
     * Cascade deletion in the database schema automatically removes associated profile rows.
     *
     * @param before Cutoff [Instant]; archived users modified before this time are deleted.
     * @return Total number of user account rows hard deleted.
     */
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

    /**
     * Converts an Exposed database [ResultRow] into a clean [User] domain aggregate.
     */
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
                jurisdiction = parseJurisdiction(this[UserProfiles.jurisdiction] ?: ""),
                designation = Designation.of(this[UserProfiles.designation]),
                persalNumber = this[UserProfiles.persal_number] ?: ""
            )
        } else {
            UserProfile.default()
        }

        return User(
            id = userId,
            credentials = credentials,
            profile = profile,
            status = status
        )
    }

    companion object {
        /**
         * Parses a raw jurisdiction string from the database into an [EducationJurisdiction] instance.
         *
         * Defaults to [EducationJurisdiction.CircuitManagementCenter] for custom district labels,
         * or [EducationJurisdiction.Unspecified] for empty or unrecognized strings.
         *
         * @param value Raw string value retrieved from database `jurisdiction` column.
         * @return Resolved [EducationJurisdiction] domain value object.
         */
        fun parseJurisdiction(value: String): EducationJurisdiction = when (value) {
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
}
