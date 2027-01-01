package za.org.ecdoe.elevate.data.repository

import kotlinx.coroutines.test.runTest
import org.jetbrains.exposed.v1.core.Schema
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.SchemaUtils
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.logger.slf4jLogger
import org.koin.test.KoinTest
import org.koin.test.get
import org.slf4j.LoggerFactory
import za.org.ecdoe.elevate.UserStatus
import za.org.ecdoe.elevate.data.schema.SchemaEnvironment
import za.org.ecdoe.elevate.data.schema.tables.UserAccounts
import za.org.ecdoe.elevate.di.dataModule
import za.org.ecdoe.elevate.di.securityModule
import za.org.ecdoe.elevate.value.Email
import za.org.ecdoe.elevate.value.UserId
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.time.Clock
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

@OptIn(ExperimentalUuidApi::class)
class ExposedAuthRepositoryTest : KoinTest {

    private val logger = LoggerFactory.getLogger(ExposedAuthRepositoryTest::class.java)

    private lateinit var db: Database
    private lateinit var schema: Schema
    private lateinit var repository: AuthRepository

    @BeforeTest
    fun setUp() {
        startKoin {
            modules(securityModule(), dataModule())
            slf4jLogger()
        }

        db = get<Database>()
        repository = get<AuthRepository>()
        schema = SchemaEnvironment.SCHEMA

        transaction(db) {
//            SchemaUtils.setSchema(SchemaEnvironment.SCHEMA)
//            SchemaUtils.dropSchema(SchemaEnvironment.SCHEMA, cascade = true)
            SchemaUtils.createSchema(schema)
            SchemaUtils.setSchema(schema)
            SchemaUtils.create(UserAccounts)
        }
    }

    @AfterTest
    fun tearDown() {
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

    // --- Helper function to insert test user ---

    private fun insertTestUser(
        id: UserId = UserId(Uuid.generateV7()),
        username: String = "user_${Uuid.generateV7().toString().takeLast(8)}",
        email: String = "user_${Uuid.generateV7().toString().takeLast(8)}@example.com",
        hash: String = "\$argon2id\$v=19\$m=65536,t=3,p=4\$testHash123",
        status: UserStatus = UserStatus.Active,
    ): UserId {
        transaction(db) {
            SchemaUtils.setSchema(schema)
            UserAccounts.insert {
                it[UserAccounts.id] = id.value
                it[UserAccounts.username] = username
                it[UserAccounts.email] = email
                it[UserAccounts.hash] = hash
                it[UserAccounts.status] = status
                it[UserAccounts.ts_created] = Clock.System.now().epochSeconds
                it[UserAccounts.ts_updated] = Clock.System.now().epochSeconds
            }
        }
        return id
    }

    // --- Test Cases ---

    @Test
    fun `getPasswordHash by UserId returns hash when user exists`() = runTest {
        logTestStart(
            "getPasswordHash by UserId returns hash when user exists",
            "Verify retrieving password hash by UserId."
        )

        val expectedHash = "\$argon2id\$v=19\$m=65536,t=3,p=4\$secretHash1"
        val userId = insertTestUser(hash = expectedHash)
        logStep(1, "Inserted test user into database", "id=$userId")

        logStep(2, "Fetching password hash by UserId")
        val result = repository.getPasswordHash(userId)

        logVerify("Checking returned password hash")
        assertEquals(expectedHash, result)

        logTestSuccess("getPasswordHash by UserId returns hash when user exists")
    }

    @Test
    fun `getPasswordHash by UserId returns null when user does not exist`() = runTest {
        logTestStart(
            "getPasswordHash by UserId returns null when user does not exist",
            "Verify querying non-existent UserId returns null."
        )

        val nonExistentId = UserId(Uuid.generateV7())
        logStep(1, "Generated random non-existent UserId", "id=$nonExistentId")

        logStep(2, "Fetching password hash by UserId")
        val result = repository.getPasswordHash(nonExistentId)

        logVerify("Checking result is null")
        assertNull(result)

        logTestSuccess("getPasswordHash by UserId returns null when user does not exist")
    }

    @Test
    fun `getPasswordHash by username returns hash when user exists`() = runTest {
        logTestStart(
            "getPasswordHash by username returns hash when user exists",
            "Verify retrieving password hash by username."
        )

        val targetUsername = "alice_${Uuid.generateV7().toString().takeLast(8)}"
        val expectedHash = "\$argon2id\$v=19\$m=65536,t=3,p=4\$aliceHash"
        insertTestUser(username = targetUsername, hash = expectedHash)
        logStep(1, "Inserted test user with username", "username=$targetUsername")

        logStep(2, "Fetching password hash by username")
        val result = repository.getPasswordHash(targetUsername)

        logVerify("Checking returned password hash")
        assertEquals(expectedHash, result)

        logTestSuccess("getPasswordHash by username returns hash when user exists")
    }

    @Test
    fun `getPasswordHash by username returns null when username does not exist`() = runTest {
        logTestStart(
            "getPasswordHash by username returns null when username does not exist",
            "Verify querying non-existent username returns null."
        )

        logStep(1, "Fetching password hash for non-existent username")
        val result = repository.getPasswordHash("unknown_user_${Uuid.generateV7().toString().takeLast(8)}")

        logVerify("Checking result is null")
        assertNull(result)

        logTestSuccess("getPasswordHash by username returns null when username does not exist")
    }

    @Test
    fun `getPasswordHash by Email returns hash when user exists`() = runTest {
        logTestStart(
            "getPasswordHash by Email returns hash when user exists",
            "Verify retrieving password hash by Email value object."
        )

        val emailString = "bob_${Uuid.generateV7().toString().takeLast(8)}@ecdoe.gov.za"
        val expectedHash = "\$argon2id\$v=19\$m=65536,t=3,p=4\$bobHash"
        insertTestUser(email = emailString, hash = expectedHash)
        logStep(1, "Inserted test user with email", "email=$emailString")

        logStep(2, "Fetching password hash by Email object")
        val result = repository.getPasswordHash(Email(emailString))

        logVerify("Checking returned password hash")
        assertEquals(expectedHash, result)

        logTestSuccess("getPasswordHash by Email returns hash when user exists")
    }

    @Test
    fun `getPasswordHash by Email returns null when email does not exist`() = runTest {
        logTestStart(
            "getPasswordHash by Email returns null when email does not exist",
            "Verify querying non-existent Email returns null."
        )

        logStep(1, "Fetching password hash for non-existent Email")
        val result = repository.getPasswordHash(Email("notfound@example.com"))

        logVerify("Checking result is null")
        assertNull(result)

        logTestSuccess("getPasswordHash by Email returns null when email does not exist")
    }

    @Test
    fun `getAccountStatus returns correct UserStatus when user exists`() = runTest {
        logTestStart(
            "getAccountStatus returns correct UserStatus when user exists",
            "Verify querying account lifecycle status for existing user."
        )

        val expectedStatus = UserStatus.Suspended
        val userId = insertTestUser(status = expectedStatus)
        logStep(1, "Inserted user with status", "status=$expectedStatus")

        logStep(2, "Fetching account status by UserId")
        val result = repository.getAccountStatus(userId)

        logVerify("Checking returned status matches inserted status")
        assertEquals(expectedStatus, result)

        logTestSuccess("getAccountStatus returns correct UserStatus when user exists")
    }

    @Test
    fun `getAccountStatus returns null when user does not exist`() = runTest {
        logTestStart(
            "getAccountStatus returns null when user does not exist",
            "Verify querying account status for non-existent user returns null."
        )

        val nonExistentId = UserId(Uuid.generateV7())
        logStep(1, "Fetching account status for non-existent UserId")
        val result = repository.getAccountStatus(nonExistentId)

        logVerify("Checking result is null")
        assertNull(result)

        logTestSuccess("getAccountStatus returns null when user does not exist")
    }

    @Test
    fun `updatePasswordHash updates hash in database`() = runTest {
        logTestStart(
            "updatePasswordHash updates hash in database",
            "Verify updating password hash for an existing user account."
        )

        val initialHash = "\$argon2id\$v=19\$oldHash"
        val newHash = "\$argon2id\$v=19\$newSecureHash456"
        val userId = insertTestUser(hash = initialHash)
        logStep(1, "Inserted test user with initial hash", "hash=$initialHash")

        logStep(2, "Updating password hash")
        repository.updatePasswordHash(userId, newHash)

        logStep(3, "Re-querying password hash")
        val updatedResult = repository.getPasswordHash(userId)

        logVerify("Checking password hash was updated")
        assertEquals(newHash, updatedResult)

        logTestSuccess("updatePasswordHash updates hash in database")
    }

    @Test
    fun `setAccountStatus updates status in database`() = runTest {
        logTestStart(
            "setAccountStatus updates status in database",
            "Verify updating account lifecycle status."
        )

        val userId = insertTestUser(status = UserStatus.Active)
        logStep(1, "Inserted test user with Active status")

        logStep(2, "Updating status to Locked")
        repository.setAccountStatus(userId, UserStatus.Locked)

        logStep(3, "Re-querying account status")
        val updatedStatus = repository.getAccountStatus(userId)

        logVerify("Checking status was updated to Locked")
        assertEquals(UserStatus.Locked, updatedStatus)

        logTestSuccess("setAccountStatus updates status in database")
    }

    @Test
    fun `execute transactional scope groups multiple operations atomically`() = runTest {
        logTestStart(
            "execute transactional scope groups multiple operations atomically",
            "Verify executing multiple repository operations inside execute block."
        )

        val userId = insertTestUser(hash = "oldHash", status = UserStatus.Active)
        val newHash = "newUpdatedHash"
        val newStatus = UserStatus.Suspended

        logStep(1, "Executing multiple operations inside repository.execute block")
        val executionResult = repository.execute {
            updatePasswordHash(userId, newHash)
            setAccountStatus(userId, newStatus)
            getAccountStatus(userId)
        }

        logVerify("Checking returned value from execute block")
        assertEquals(newStatus, executionResult)

        logStep(2, "Verifying database state after transaction completion")
        val finalHash = repository.getPasswordHash(userId)
        val finalStatus = repository.getAccountStatus(userId)

        assertEquals(newHash, finalHash)
        assertEquals(newStatus, finalStatus)

        logTestSuccess("execute transactional scope groups multiple operations atomically")
    }

    @Test
    fun `execute transactional scope rolls back all operations on failure`() = runTest {
        logTestStart(
            "execute transactional scope rolls back all operations on failure",
            "Verify transaction rollback when an exception occurs inside execute block."
        )

        val initialHash = "originalHash"
        val initialStatus = UserStatus.Active
        val userId = insertTestUser(hash = initialHash, status = initialStatus)

        logStep(1, "Attempting execute block that throws exception halfway through")
        assertFailsWith<IllegalStateException> {
            repository.execute {
                updatePasswordHash(userId, "shouldBeRolledBackHash")
                setAccountStatus(userId, UserStatus.Archived)
                error("Simulated transaction error")
            }
        }

        logStep(2, "Verifying database state remains unchanged after rollback")
        val currentHash = repository.getPasswordHash(userId)
        val currentStatus = repository.getAccountStatus(userId)

        logVerify("Checking hash was rolled back")
        assertEquals(initialHash, currentHash)

        logVerify("Checking status was rolled back")
        assertEquals(initialStatus, currentStatus)

        logTestSuccess("execute transactional scope rolls back all operations on failure")
    }
}
