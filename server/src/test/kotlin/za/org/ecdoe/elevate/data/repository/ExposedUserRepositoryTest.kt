package za.org.ecdoe.elevate.data.repository

import kotlinx.coroutines.test.runTest
import org.jetbrains.exposed.v1.core.Schema
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.SchemaUtils
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.core.logger.Level
import org.koin.logger.slf4jLogger
import org.koin.test.KoinTest
import org.koin.test.get
import org.slf4j.LoggerFactory
import za.org.ecdoe.elevate.Designation
import za.org.ecdoe.elevate.UserCredentials
import za.org.ecdoe.elevate.UserRepository
import za.org.ecdoe.elevate.UserStatus
import za.org.ecdoe.elevate.data.schema.SchemaEnvironment
import za.org.ecdoe.elevate.data.schema.tables.UserAccounts
import za.org.ecdoe.elevate.data.schema.tables.UserProfiles
import za.org.ecdoe.elevate.di.dataModule
import za.org.ecdoe.elevate.di.securityModule
import za.org.ecdoe.elevate.value.Contact
import za.org.ecdoe.elevate.value.EducationJurisdiction
import za.org.ecdoe.elevate.value.Email
import za.org.ecdoe.elevate.value.Ethnicity
import za.org.ecdoe.elevate.value.Gender
import za.org.ecdoe.elevate.value.UserId
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

@OptIn(ExperimentalUuidApi::class)
class ExposedUserRepositoryTest : KoinTest {

    private val logger = LoggerFactory.getLogger(ExposedUserRepositoryTest::class.java)

    private lateinit var db: Database
    private lateinit var schema: Schema
    private lateinit var repository: UserRepository

    @BeforeTest
    fun setUp() {
        startKoin {
            modules(securityModule(), dataModule())
            slf4jLogger()

        }

        db = get<Database>()
        repository = get<UserRepository>()
        schema = SchemaEnvironment.SCHEMA

        transaction(db) {
            SchemaUtils.createSchema(schema)
            SchemaUtils.setSchema(schema)
            SchemaUtils.create(UserAccounts, UserProfiles)
        }
    }

    @AfterTest
    fun tearDown() {
        transaction(db) {
            SchemaUtils.setSchema(SchemaEnvironment.SCHEMA)
            SchemaUtils.dropSchema(SchemaEnvironment.SCHEMA, cascade = true)
        }
        stopKoin()
    }

    // --- Logging Helpers ---

    private fun logTestStart(testName: String, description: String) {
        logger.info("\n==========================================================================================")
        logger.info("  🧪 TEST: $testName")
        logger.info("  🎯 GOAL: $description")
        logger.info("==========================================================================================")
    }

    private fun logStep(stepNumber: Int, title: String, details: String = "") {
        val detailsFormatted = if (details.isNotBlank()) " -> $details" else ""
        logger.info("  🔹 [Step $stepNumber] $title$detailsFormatted")
    }

    private fun logVerify(checkDescription: String) {
        logger.info("  🔍 [Verify] $checkDescription")
    }

    private fun logTestSuccess(testName: String) {
        logger.info("  ✅ [Passed] $testName")
        logger.info("==========================================================================================\n")
    }

    // --- Test Cases ---

    @Test
    fun `findById returns null when user does not exist`() = runTest {
        logTestStart(
            "findById returns null when user does not exist",
            "Verify that querying a non-existent UserId returns null without raising exceptions."
        )

        val nonExistentId = UserId(Uuid.generateV7())
        logStep(1, "Generated random target UserId", "id=$nonExistentId")

        logStep(2, "Querying repository via findById(id)")
        val result = repository.findById(nonExistentId)

        logVerify("Checking that returned result is null")
        assertNull(result)

        logTestSuccess("findById returns null when user does not exist")
    }

    @Test
    fun `upsertAccount creates user and findById retrieves user`() = runTest {
        logTestStart(
            "upsertAccount creates user and findById retrieves user",
            "Verify account creation via upsertAccount and full retrieval of credentials via findById."
        )

        val userId = UserId(Uuid.generateV7())
        val email = Email("john.doe@example.com")
        val username = "johndoe"
        val hash = "hashed_secret_123"

        logStep(1, "Preparing account test parameters", "userId=$userId, username=$username, email=${email.value}")

        logStep(2, "Invoking repository.upsertAccount to insert new user account")
        repository.upsertAccount(
            id = userId,
            username = username,
            email = email,
            passwordHash = hash,
            status = UserStatus.Active,
            updatePassword = false
        )

        logStep(3, "Retrieving user from database via repository.findById(userId)")
        val retrievedUser = repository.findById(userId)

        logVerify("Asserting retrieved user matches inserted account details")
        assertNotNull(retrievedUser, "Retrieved user should not be null")
        assertEquals(userId, retrievedUser.id, "User ID must match")
        assertEquals(email, retrievedUser.credentials.email, "Primary email must match")
        assertEquals(username, retrievedUser.credentials.username, "Username must match")
        assertEquals(UserStatus.Active, retrievedUser.status, "Account status must be Active")

        logTestSuccess("upsertAccount creates user and findById retrieves user")
    }

    @Test
    fun `upsertProfile attaches profile data to existing account`() = runTest {
        logTestStart(
            "upsertProfile attaches profile data to existing account",
            "Verify attaching comprehensive personal/professional profile details to an existing account row."
        )

        val userId = UserId(Uuid.generateV7())
        val email = Email("sarah.connor@example.com")
        val username = "sconnor"

        logStep(1, "Creating base user account for profile attachment", "userId=$userId")
        repository.upsertAccount(
            id = userId,
            username = username,
            email = email,
            passwordHash = "hash123",
            status = UserStatus.Active
        )

        logStep(2, "Attaching UserProfile via repository.upsertProfile")
        repository.upsertProfile(
            userId = userId,
            firstNames = listOf("Sarah", "Jean"),
            familyName = "Connor",
            date_of_birth = 473385600000L,
            ethnicity = Ethnicity.African,
            gender = Gender.Female,
            is_disabled = false,
            designation = Designation.Official,
            sace_number = "SACE12345",
            persal_number = "PERSAL6789",
            jurisdiction = EducationJurisdiction.HeadOffice,
            contacts = listOf(Contact("0821234567")),
            emails = listOf(Email("secondary@example.com"))
        )

        logStep(3, "Retrieving complete User aggregate via repository.findById(userId)")
        val retrieved = repository.findById(userId)

        logVerify("Checking joined profile attributes (first names, family name, designation, SACE, PERSAL, jurisdiction)")
        assertNotNull(retrieved, "Joined user aggregate must exist")
        assertEquals(listOf("Sarah", "Jean"), retrieved.profile.firstNames, "First names must match")
        assertEquals("Connor", retrieved.profile.familyName, "Family name must match")
        assertEquals(Designation.Official, retrieved.profile.designation, "Designation must match")
        assertEquals("SACE12345", retrieved.profile.saceNumber, "SACE number must match")
        assertEquals("PERSAL6789", retrieved.profile.persalNumber, "PERSAL number must match")
        assertEquals(EducationJurisdiction.HeadOffice, retrieved.profile.jurisdiction, "Jurisdiction must match")
        assertEquals(1, retrieved.profile.contactNumbers.size, "Contact list size must match")
        assertEquals("0821234567", retrieved.profile.contactNumbers.first().value, "Contact phone number must match")

        logTestSuccess("upsertProfile attaches profile data to existing account")
    }

    @Test
    fun `findByEmail retrieves user matching primary account email`() = runTest {
        logTestStart(
            "findByEmail retrieves user matching primary account email",
            "Verify querying user accounts by primary account email address."
        )

        val userId = UserId(Uuid.generateV7())
        val email = Email("unique.email@example.com")

        logStep(1, "Inserting user with unique primary email", "email=${email.value}")
        repository.upsertAccount(
            id = userId,
            username = "uniqueuser",
            email = email,
            passwordHash = "pass123",
            status = UserStatus.Active
        )

        logStep(2, "Executing findByEmail for registered email", "email=${email.value}")
        val result = repository.findByEmail(email)

        logVerify("Checking returned user matches target userId")
        assertNotNull(result, "Result should not be null for existing email")
        assertEquals(userId, result.id, "Retrieved user ID must match")

        logStep(3, "Executing findByEmail for non-existent email")
        val nonExistent = repository.findByEmail(Email("notfound@example.com"))

        logVerify("Checking that non-existent email query returns null")
        assertNull(nonExistent, "Non-existent email search must return null")

        logTestSuccess("findByEmail retrieves user matching primary account email")
    }

    @Test
    fun `findByUsername retrieves user matching exact username`() = runTest {
        logTestStart(
            "findByUsername retrieves user matching exact username",
            "Verify retrieving account details by unique username query."
        )

        val userId = UserId(Uuid.generateV7())
        val username = "target_username"

        logStep(1, "Inserting user account with target username", "username=$username")
        repository.upsertAccount(
            id = userId,
            username = username,
            email = Email("target@example.com"),
            passwordHash = "pass123",
            status = UserStatus.Active
        )

        logStep(2, "Querying findByUsername(target_username)")
        val result = repository.findByUsername(username)

        logVerify("Checking matched user ID")
        assertNotNull(result, "User matching username must be found")
        assertEquals(userId, result.id, "User ID must match target user")

        logStep(3, "Querying findByUsername for non-existent username")
        val nonExistent = repository.findByUsername("unknown_username")

        logVerify("Asserting non-existent username query returns null")
        assertNull(nonExistent, "Search for non-existent username must return null")

        logTestSuccess("findByUsername retrieves user matching exact username")
    }

    @Test
    fun `findByIds retrieves list of users matching set of IDs`() = runTest {
        logTestStart(
            "findByIds retrieves list of users matching set of IDs",
            "Verify batch querying users by a set of UserIds with empty set handling."
        )

        val id1 = UserId(Uuid.generateV7())
        val id2 = UserId(Uuid.generateV7())

        logStep(1, "Inserting two user accounts for batch query testing", "id1=$id1, id2=$id2")
        repository.upsertAccount(id = id1, username = "u1", email = Email("e1@example.com"), passwordHash = "h", status = UserStatus.Active)
        repository.upsertAccount(id = id2, username = "u2", email = Email("e2@example.com"), passwordHash = "h", status = UserStatus.Active)

        logStep(2, "Executing findByIds with an empty set of IDs")
        val emptyResult = repository.findByIds(emptySet())

        logVerify("Checking that empty input set yields empty result list immediately")
        assertTrue(emptyResult.isEmpty(), "Empty set query must return empty list")

        logStep(3, "Executing findByIds with set of 2 registered UserIds")
        val matchedList = repository.findByIds(setOf(id1, id2))

        logVerify("Checking that returned list contains both user accounts")
        assertEquals(2, matchedList.size, "Batch query must return exactly 2 users")
        assertTrue(matchedList.any { it.id == id1 }, "User 1 must be present in result")
        assertTrue(matchedList.any { it.id == id2 }, "User 2 must be present in result")

        logTestSuccess("findByIds retrieves list of users matching set of IDs")
    }

    @Test
    fun `findByStatus filters users by status with pagination`() = runTest {
        logTestStart(
            "findByStatus filters users by status with pagination",
            "Verify querying users filtered by UserStatus with page size and page index pagination."
        )

        val active1 = UserId(Uuid.generateV7())
        val active2 = UserId(Uuid.generateV7())
        val locked = UserId(Uuid.generateV7())

        logStep(1, "Seeding database with 2 Active users and 1 Locked user")
        repository.upsertAccount(id = active1, username = "act1", email = Email("act1@example.com"), passwordHash = "h", status = UserStatus.Active)
        repository.upsertAccount(id = active2, username = "act2", email = Email("act2@example.com"), passwordHash = "h", status = UserStatus.Active)
        repository.upsertAccount(id = locked, username = "lock1", email = Email("lock1@example.com"), passwordHash = "h", status = UserStatus.Locked)

        logStep(2, "Querying findByStatus(status=Active, pageSize=10, page=0)")
        val activeUsers = repository.findByStatus(status = UserStatus.Active, pageSize = 10, page = 0)

        logVerify("Asserting 2 Active users returned")
        assertEquals(2, activeUsers.size, "Should return both Active users")

        logStep(3, "Testing pagination: pageSize=1, page=0")
        val paginatedPage0 = repository.findByStatus(status = UserStatus.Active, pageSize = 1, page = 0)
        assertEquals(1, paginatedPage0.size, "Page 0 should return 1 record")

        logStep(4, "Testing pagination: pageSize=1, page=1")
        val paginatedPage1 = repository.findByStatus(status = UserStatus.Active, pageSize = 1, page = 1)
        assertEquals(1, paginatedPage1.size, "Page 1 should return 1 record")

        logStep(5, "Querying findByStatus(status=Locked, pageSize=10, page=0)")
        val lockedUsers = repository.findByStatus(status = UserStatus.Locked, pageSize = 10, page = 0)

        logVerify("Asserting 1 Locked user returned")
        assertEquals(1, lockedUsers.size, "Should return 1 Locked user")
        assertEquals(locked, lockedUsers.first().id, "Returned user must be the locked user")

        logTestSuccess("findByStatus filters users by status with pagination")
    }

    @Test
    fun `confirmUniqueCredentials passes for unique credentials and fails on duplicates`() = runTest {
        logTestStart(
            "confirmUniqueCredentials passes for unique credentials and fails on duplicates",
            "Verify credential uniqueness validation against existing account emails and usernames."
        )

        val existingUserId = UserId(Uuid.generateV7())
        val existingEmail = Email("existing@example.com")
        val existingUsername = "existinguser"

        logStep(1, "Seeding existing user account", "username=$existingUsername, email=${existingEmail.value}")
        repository.upsertAccount(
            id = existingUserId,
            username = existingUsername,
            email = existingEmail,
            passwordHash = "hash",
            status = UserStatus.Active
        )

        logStep(2, "Validating unique credentials (brand new username and email)")
        val uniqueCreds = UserCredentials(username = "brandnew", email = Email("brandnew@example.com"))
        val confirmed = repository.confirmUniqueCredentials(uniqueCreds)

        logVerify("Unique credentials pass validation")
        assertEquals(uniqueCreds, confirmed, "Validation should return the unique credentials object")

        logStep(3, "Testing validation with duplicate email")
        assertFailsWith<IllegalArgumentException> {
            repository.confirmUniqueCredentials(UserCredentials(username = "othername", email = existingEmail))
        }
        logger.info("  ✓ Correctly threw IllegalArgumentException on duplicate email")

        logStep(4, "Testing validation with duplicate username")
        assertFailsWith<IllegalArgumentException> {
            repository.confirmUniqueCredentials(UserCredentials(username = existingUsername, email = Email("other@example.com")))
        }
        logger.info("  ✓ Correctly threw IllegalArgumentException on duplicate username")

        logTestSuccess("confirmUniqueCredentials passes for unique credentials and fails on duplicates")
    }

    @Test
    fun `upsertProfile throws when user account does not exist`() = runTest {
        logTestStart(
            "upsertProfile throws when user account does not exist",
            "Verify that attempting to create a profile for a non-existent UserId throws IllegalArgumentException."
        )

        val nonExistentUser = UserId(Uuid.generateV7())
        logStep(1, "Attempting upsertProfile for non-existent UserId", "id=$nonExistentUser")

        logVerify("Asserting IllegalArgumentException is thrown due to missing foreign account key")
        assertFailsWith<IllegalArgumentException> {
            repository.upsertProfile(
                userId = nonExistentUser,
                firstNames = listOf("Ghost"),
                familyName = "User",
                date_of_birth = 0L,
                ethnicity = Ethnicity.African,
                gender = Gender.Male,
                is_disabled = false,
                designation = Designation.General,
                sace_number = "111",
                persal_number = "222",
                jurisdiction = EducationJurisdiction.HeadOffice,
                contacts = emptyList(),
                emails = emptyList()
            )
        }

        logTestSuccess("upsertProfile throws when user account does not exist")
    }

    @Test
    fun `getPasswordHash returns correct hash or null if not found`() = runTest {
        logTestStart(
            "getPasswordHash returns correct hash or null if not found",
            "Verify querying password hash by UserId."
        )

        val userId = UserId(Uuid.generateV7())
        val secretHash = "my_super_secret_hash"

        logStep(1, "Creating user account with secret password hash", "userId=$userId")
        repository.upsertAccount(
            id = userId,
            username = "hashuser",
            email = Email("hash@example.com"),
            passwordHash = secretHash,
            status = UserStatus.Active
        )

        logStep(2, "Invoking repository.getPasswordHash(userId)")
        val retrievedHash = repository.getPasswordHash(userId)

        logVerify("Checking that retrieved password hash matches secret hash")
        assertEquals(secretHash, retrievedHash, "Retrieved password hash must match")

        logStep(3, "Invoking repository.getPasswordHash for non-existent UserId")
        val missingHash = repository.getPasswordHash(UserId(Uuid.generateV7()))

        logVerify("Asserting query for non-existent user returns null")
        assertNull(missingHash, "Password hash query for missing user must return null")

        logTestSuccess("getPasswordHash returns correct hash or null if not found")
    }

    @Test
    fun `archiveAll updates multiple accounts to Archived status`() = runTest {
        logTestStart(
            "archiveAll updates multiple accounts to Archived status",
            "Verify bulk updating user account statuses to UserStatus.Archived."
        )

        val u1 = UserId(Uuid.generateV7())
        val u2 = UserId(Uuid.generateV7())

        logStep(1, "Creating two active user accounts", "u1=$u1, u2=$u2")
        repository.upsertAccount(id = u1, username = "arch1", email = Email("arch1@example.com"), passwordHash = "h", status = UserStatus.Active)
        repository.upsertAccount(id = u2, username = "arch2", email = Email("arch2@example.com"), passwordHash = "h", status = UserStatus.Active)

        logStep(2, "Invoking repository.archiveAll(setOf(u1, u2))")
        val updatedCount = repository.archiveAll(setOf(u1, u2))

        logVerify("Checking that modified count equals 2 and user statuses are Archived")
        assertEquals(2, updatedCount, "archiveAll should update 2 records")

        val user1 = repository.findById(u1)
        val user2 = repository.findById(u2)
        assertEquals(UserStatus.Archived, user1?.status, "User 1 status must be Archived")
        assertEquals(UserStatus.Archived, user2?.status, "User 2 status must be Archived")

        logTestSuccess("archiveAll updates multiple accounts to Archived status")
    }

    @Test
    fun `hardDeleteArchived permanently removes expired archived accounts`() = runTest {
        logTestStart(
            "hardDeleteArchived permanently removes expired archived accounts",
            "Verify retention cleanup of archived user accounts modified prior to a cutoff timestamp."
        )

        val u1 = UserId(Uuid.generateV7())

        logStep(1, "Creating user account and profile", "userId=$u1")
        repository.upsertAccount(id = u1, username = "del1", email = Email("del1@example.com"), passwordHash = "h", status = UserStatus.Active)
        repository.upsertProfile(
            userId = u1,
            firstNames = listOf("Delete"),
            familyName = "Me",
            date_of_birth = 0L,
            ethnicity = Ethnicity.African,
            gender = Gender.Male,
            is_disabled = false,
            designation = Designation.General,
            sace_number = "DEL123",
            persal_number = "DEL456",
            jurisdiction = EducationJurisdiction.HeadOffice,
            contacts = emptyList(),
            emails = emptyList()
        )

        logStep(2, "Archiving user account")
        repository.archiveAll(setOf(u1))

        logStep(3, "Invoking hardDeleteArchived with a future cutoff timestamp")
        val futureCutoff = Clock.System.now() + 1.days
        val deletedCount = repository.hardDeleteArchived(futureCutoff)

        logVerify("Checking that 1 account was hard deleted and account/profile no longer exist")
        assertEquals(1, deletedCount, "hardDeleteArchived should return 1 deleted record")

        val deletedUser = repository.findById(u1)
        assertNull(deletedUser, "Deleted user should no longer exist in the database")

        logTestSuccess("hardDeleteArchived permanently removes expired archived accounts")
    }
}
