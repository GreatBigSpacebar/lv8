package za.org.ecdoe.elevate.core.services

import de.mkammerer.argon2.Argon2Factory
import kotlinx.coroutines.test.runTest
import za.org.ecdoe.elevate.Designation
import za.org.ecdoe.elevate.UserCredentials
import za.org.ecdoe.elevate.UserStatus
import za.org.ecdoe.elevate.aggregate.User
import za.org.ecdoe.elevate.data.repository.UserRepository
import za.org.ecdoe.elevate.dto.UpdateProfileRequest
import za.org.ecdoe.elevate.security.auth.password.PasswordHashProvider
import za.org.ecdoe.elevate.security.auth.password.PasswordHasher_Argon2
import za.org.ecdoe.elevate.services.UserService
import za.org.ecdoe.elevate.value.Contact
import za.org.ecdoe.elevate.value.Email
import za.org.ecdoe.elevate.value.Ethnicity
import za.org.ecdoe.elevate.value.Gender
import za.org.ecdoe.elevate.value.Jurisdiction
import za.org.ecdoe.elevate.value.UserId
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

@OptIn(ExperimentalUuidApi::class)
class UserServiceTest {

    private lateinit var fakeUserRepository: FakeUserRepository
    private lateinit var passwordHasher: PasswordHashProvider
    private lateinit var userService: UserService

    @BeforeTest
    fun setUp() {
        fakeUserRepository = FakeUserRepository()
        val argon2 = Argon2Factory.create(Argon2Factory.Argon2Types.ARGON2id)
        passwordHasher = PasswordHasher_Argon2(argon2)
        userService = UserService(fakeUserRepository, passwordHasher)
    }

    // --- Query Operations Tests ---

    @Test
    fun `getUserById returns correct user when exists`() = runTest {
        val user = createTestUser("john.doe", "john@example.org")
        fakeUserRepository.saveUser(user)

        val result = userService.getUserById(user.id)

        assertNotNull(result)
        assertEquals(user.id, result.id)
        assertEquals("john.doe", result.credentials.username)
    }

    @Test
    fun `getUserById returns null when user does not exist`() = runTest {
        val nonExistentId = UserId(Uuid.generateV7())
        val result = userService.getUserById(nonExistentId)

        assertNull(result)
    }

    @Test
    fun `getUserByEmail returns correct user when email exists`() = runTest {
        val user = createTestUser("jane.doe", "jane@example.org")
        fakeUserRepository.saveUser(user)

        val result = userService.getUserByEmail(Email("jane@example.org"))

        assertNotNull(result)
        assertEquals(user.id, result.id)
        assertEquals("jane.doe", result.credentials.username)
    }

    @Test
    fun `getUserByEmail returns null when email does not exist`() = runTest {
        val result = userService.getUserByEmail(Email("unknown@example.org"))

        assertNull(result)
    }

    @Test
    fun `getUserByUsername returns correct user when username exists`() = runTest {
        val user = createTestUser("alice_smith", "alice@example.org")
        fakeUserRepository.saveUser(user)

        val result = userService.getUserByUsername("alice_smith")

        assertNotNull(result)
        assertEquals(user.id, result.id)
    }

    @Test
    fun `getUserByUsername returns null when username does not exist`() = runTest {
        val result = userService.getUserByUsername("ghost_user")

        assertNull(result)
    }

    @Test
    fun `getUsersByIds returns empty list when given empty set`() = runTest {
        val result = userService.getUsersByIds(emptySet())

        assertTrue(result.isEmpty())
    }

    @Test
    fun `getUsersByIds returns matching users for valid set of IDs`() = runTest {
        val user1 = createTestUser("user1", "user1@example.org")
        val user2 = createTestUser("user2", "user2@example.org")
        fakeUserRepository.saveUser(user1)
        fakeUserRepository.saveUser(user2)

        val result = userService.getUsersByIds(setOf(user1.id, user2.id))

        assertEquals(2, result.size)
        assertTrue(result.any { it.id == user1.id })
        assertTrue(result.any { it.id == user2.id })
    }

    // --- Command / Mutation Operations Tests ---

    @Test
    fun `updateProfile successfully updates profile for existing active user`() = runTest {
        val user = createTestUser("profile_user", "profile@example.org")
        fakeUserRepository.saveUser(user)

        val updateRequest = UpdateProfileRequest(
            id = user.id,
            first_names = listOf("UpdatedFirstName"),
            family_name = "UpdatedFamilyName",
            date_of_birth = 946684800000L,
            ethnicity = null,
            gender = null,
            is_disabled = false,
            designation = null,
            sace_number = null,
            persal_number = null,
            jurisdiction = null,
            contact_numbers = null,
            contact_emails = null,
        )

        userService.updateProfile(user.id, updateRequest)

        val updatedUser = userService.getUserById(user.id)
        assertNotNull(updatedUser)
        assertEquals(listOf("UpdatedFirstName"), updatedUser.profile.firstNames)
        assertEquals("UpdatedFamilyName", updatedUser.profile.familyName)
    }

    @Test
    fun `updateProfile throws NoSuchElementException for non-existent user`() = runTest {
        val nonExistentId = UserId(Uuid.generateV7())
        val updateRequest = UpdateProfileRequest(
            id = nonExistentId,
            first_names = listOf("Foo"),
            family_name = "Bar",
            date_of_birth = null,
            ethnicity = null,
            gender = null,
            is_disabled = null,
            designation = null,
            sace_number = null,
            persal_number = null,
            jurisdiction = null,
            contact_numbers = null,
            contact_emails = null,
        )

        assertFailsWith<NoSuchElementException> {
            userService.updateProfile(nonExistentId, updateRequest)
        }
    }

    @Test
    fun `updateProfile throws IllegalArgumentException when user is archived`() = runTest {
        val archivedUser = createTestUser("archived_user", "archived@example.org", status = UserStatus.Archived)
        fakeUserRepository.saveUser(archivedUser)

        val updateRequest = UpdateProfileRequest(
            id = archivedUser.id,
            first_names = listOf("NewName"),
            family_name = "NewFamily",
            date_of_birth = null,
            ethnicity = null,
            gender = null,
            is_disabled = null,
            designation = null,
            sace_number = null,
            persal_number = null,
            jurisdiction = null,
            contact_numbers = null,
            contact_emails = null,
        )

        assertFailsWith<IllegalArgumentException> {
            userService.updateProfile(archivedUser.id, updateRequest)
        }
    }

    @Test
    fun `updateCredentials successfully updates account username and email`() = runTest {
        val user = createTestUser("old_username", "old@example.org")
        fakeUserRepository.saveUser(user)

        val newCredentials = UserCredentials(
            username = "new_username",
            email = Email("new@example.org"),
        )

        userService.updateCredentials(user.id, newCredentials)

        val updatedUser = userService.getUserById(user.id)
        assertNotNull(updatedUser)
        assertEquals("new_username", updatedUser.credentials.username)
        assertEquals(Email("new@example.org"), updatedUser.credentials.email)
    }

    @Test
    fun `updateCredentials validates username and throws exception when blank`() = runTest {
        val user = createTestUser("valid_user", "valid@example.org")
        fakeUserRepository.saveUser(user)

        val invalidCredentials = UserCredentials(
            username = "   ",
            email = Email("valid@example.org"),
        )

        assertFailsWith<IllegalArgumentException> {
            userService.updateCredentials(user.id, invalidCredentials)
        }
    }

    @Test
    fun `updateCredentials validates username and throws exception when exceeds 64 chars`() = runTest {
        val user = createTestUser("valid_user2", "valid2@example.org")
        fakeUserRepository.saveUser(user)

        val invalidCredentials = UserCredentials(
            username = "a".repeat(65),
            email = Email("valid2@example.org"),
        )

        assertFailsWith<IllegalArgumentException> {
            userService.updateCredentials(user.id, invalidCredentials)
        }
    }

    // --- Status & Lifecycle Operations Tests ---

    @Test
    fun `updateUserStatus updates user status correctly`() = runTest {
        val user = createTestUser("active_user", "active@example.org", status = UserStatus.Active)
        fakeUserRepository.saveUser(user)

        userService.updateUserStatus(user.id, UserStatus.Locked)

        val lockedUser = userService.getUserById(user.id)
        assertNotNull(lockedUser)
        assertEquals(UserStatus.Locked, lockedUser.status)
        assertTrue(lockedUser.isLocked())
    }

    // --- Helper Methods ---

    private fun createTestUser(
        username: String,
        emailStr: String,
        status: UserStatus = UserStatus.Active
    ): User {
        val id = UserId(Uuid.generateV7())
        return User.default().copy(
            id = id,
            credentials = UserCredentials(username = username, email = Email(emailStr)),
            status = status
        )
    }
}

/**
 * Lightweight in-memory fake implementation of [UserRepository] for unit testing.
 */
@OptIn(ExperimentalUuidApi::class)
private class FakeUserRepository : UserRepository {
    private val users = mutableMapOf<UserId, User>()
    private val passwordHashes = mutableMapOf<UserId, String>()

    fun saveUser(user: User, passwordHash: String? = null) {
        users[user.id] = user
        if (passwordHash != null) {
            passwordHashes[user.id] = passwordHash
        }
    }

    override suspend fun findById(id: UserId): User? = users[id]

    override suspend fun findByEmail(email: Email): User? =
        users.values.find { it.credentials.email == email }

    override suspend fun findByUsername(username: String): User? =
        users.values.find { it.credentials.username == username }

    override suspend fun findByIds(ids: Set<UserId>): List<User> =
        ids.mapNotNull { users[it] }

    override suspend fun findByStatus(status: UserStatus, pageSize: Int, page: Int): List<User> =
        users.values.filter { it.status == status }



    override suspend fun confirmUniqueCredentials(credentials: UserCredentials): UserCredentials {
        require(credentials.username.isNotBlank()) { "Username cannot be blank." }
        require(credentials.username.length < 65) { "Username cannot exceed 64 characters." }
        return credentials
    }

    override suspend fun upsertAccount(
        id: UserId?,
        username: String?,
        email: Email?,
        passwordHash: String?,
        status: UserStatus?,
        updatePassword: Boolean?,
    ) {
        val targetId = id ?: UserId(Uuid.generateV7())
        val existing = users[targetId] ?: User.default().copy(id = targetId)
        val newCredentials = UserCredentials(
            username = username ?: existing.credentials.username,
            email = email ?: existing.credentials.email,
        )
        val newStatus = status ?: existing.status
        users[targetId] = existing.copy(credentials = newCredentials, status = newStatus)
        if (passwordHash != null) {
            passwordHashes[targetId] = passwordHash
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
        val existing = users[userId] ?: return
        val updatedProfile = existing.profile.copy(
            firstNames = firstNames ?: existing.profile.firstNames,
            familyName = familyName ?: existing.profile.familyName
        )
        users[userId] = existing.copy(profile = updatedProfile)
    }

    override suspend fun archiveAll(id: Set<UserId>): Int {
        var count = 0
        id.forEach { userId ->
            users[userId]?.let { user ->
                users[userId] = user.copy(status = UserStatus.Archived)
                count++
            }
        }
        return count
    }

    override suspend fun hardDeleteArchived(before: Instant): Int = 0
}
