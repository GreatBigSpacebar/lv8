package za.org.ecdoe.elevate.core.services

import kotlinx.coroutines.test.runTest
import za.org.ecdoe.elevate.Designation
import za.org.ecdoe.elevate.Portfolio
import za.org.ecdoe.elevate.UserCredentials
import za.org.ecdoe.elevate.UserStatus
import za.org.ecdoe.elevate.VerificationStatus
import za.org.ecdoe.elevate.aggregate.User
import za.org.ecdoe.elevate.auth.DefaultRoles
import za.org.ecdoe.elevate.auth.PermissionScope
import za.org.ecdoe.elevate.auth.RoleAssignment
import za.org.ecdoe.elevate.data.repository.DomainEventRepository
import za.org.ecdoe.elevate.data.repository.ElevatePlatformStore
import za.org.ecdoe.elevate.data.repository.PortfolioRepository
import za.org.ecdoe.elevate.data.repository.UserRepository
import za.org.ecdoe.elevate.dto.UpdateProfileRequest
import za.org.ecdoe.elevate.dto.UserDirectoryPageResponse
import za.org.ecdoe.elevate.rx.DefaultEventPublisher
import za.org.ecdoe.elevate.rx.DomainEventRecord
import za.org.ecdoe.elevate.security.EmailDeliveryResult
import za.org.ecdoe.elevate.security.EmailSender
import za.org.ecdoe.elevate.services.AccountSecurityService
import za.org.ecdoe.elevate.services.AuthorizationService
import za.org.ecdoe.elevate.services.PortfolioService
import za.org.ecdoe.elevate.services.UserService
import za.org.ecdoe.elevate.throwable.UserDomainError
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
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

@OptIn(ExperimentalUuidApi::class)
class UserServiceTest {
    private lateinit var userRepo: FakeUserRepository
    private lateinit var eventRepo: FakeEventRepository
    private lateinit var portfolioRepo: FakePortfolioRepository
    private lateinit var platformStore: ElevatePlatformStore
    private lateinit var authz: AuthorizationService
    private lateinit var userService: UserService
    private lateinit var portfolioService: PortfolioService
    private lateinit var adminId: UserId

    @BeforeTest
    fun setUp() {
        userRepo = FakeUserRepository()
        eventRepo = FakeEventRepository()
        portfolioRepo = FakePortfolioRepository()
        platformStore = ElevatePlatformStore()
        authz = AuthorizationService(platformStore, userRepo)
        val security = AccountSecurityService(platformStore, userRepo, authz, SilentEmailSender)
        val publisher = DefaultEventPublisher()
        userService = UserService(userRepo, eventRepo, publisher, authz, security)
        portfolioService = PortfolioService(userRepo, portfolioRepo, eventRepo, publisher, authz, platformStore)

        val admin = User.default()
        adminId = admin.id
        userRepo.save(admin)
        platformStore.userRoles[adminId] = mutableListOf(RoleAssignment(DefaultRoles.admin, PermissionScope.Province))
    }

    @Test
    fun `archived user profile cannot be updated`() = runTest {
        val archived = User.default().copy(status = UserStatus.Archived)
        userRepo.save(archived)

        assertFailsWith<UserDomainError.ArchivedProfileLocked> {
            userService.updateProfile(
                actor = adminId,
                id = archived.id,
                updatedProfile = UpdateProfileRequest(
                    id = archived.id,
                    first_names = listOf("Blocked"),
                    family_name = "Edit",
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
                ),
            )
        }
    }

    @Test
    fun `certificate prerequisite validation blocks premature awards`() = runTest {
        val user = User.default()
        userRepo.save(user)

        assertFailsWith<UserDomainError.PrerequisiteNotMet> {
            portfolioService.awardCertificate(adminId, user.id, "EC-CUR-201")
        }

        val afterPrereq = portfolioService.awardCertificate(adminId, user.id, "EC-FND-101")
        assertTrue("EC-FND-101" in afterPrereq.certificates)

        val afterAdvanced = portfolioService.awardCertificate(adminId, user.id, "EC-CUR-201")
        assertEquals(listOf("EC-FND-101", "EC-CUR-201"), afterAdvanced.certificates)
    }
}

private object SilentEmailSender : EmailSender {
    override fun send(toEmail: String, subject: String, body: String): EmailDeliveryResult =
        EmailDeliveryResult.OUTBOX_DEV
}

private class FakeEventRepository : DomainEventRepository {
    val records = mutableListOf<DomainEventRecord>()
    override suspend fun append(type: String, userId: UserId, summary: String, detail: String?) {
        records += DomainEventRecord(records.size.toString(), type, userId.toString(), 0L, summary, detail)
    }
    override suspend fun listRecent(limit: Int, typeFilter: String?): List<DomainEventRecord> = records
}

private class FakePortfolioRepository : PortfolioRepository {
    private val map = mutableMapOf<UserId, Portfolio>()
    override suspend fun getByUserId(userId: UserId): Portfolio =
        map[userId] ?: Portfolio(userId, emptyList(), emptyList())
    override suspend fun save(portfolio: Portfolio) {
        map[portfolio.userId] = portfolio
    }
}

@OptIn(ExperimentalUuidApi::class)
private class FakeUserRepository : UserRepository {
    private val users = mutableMapOf<UserId, User>()
    fun save(user: User) { users[user.id] = user }

    override suspend fun findById(id: UserId): User? = users[id]
    override suspend fun findByEmail(email: Email): User? = users.values.find { it.credentials.email.normalized() == email.normalized() }
    override suspend fun findByUsername(username: String): User? = users.values.find { it.credentials.username.equals(username, ignoreCase = true) }
    override suspend fun findByIds(ids: Set<UserId>): List<User> = ids.mapNotNull { users[it] }
    override suspend fun findByStatus(status: UserStatus, pageSize: Int, page: Int): List<User> =
        users.values.filter { it.status == status }
    override suspend fun findDirectory(
        query: String?,
        status: UserStatus?,
        designation: Designation?,
        jurisdiction: String?,
        pageSize: Int,
        page: Int,
    ): UserDirectoryPageResponse = UserDirectoryPageResponse(users.values.toList(), users.size, page, pageSize)
    override suspend fun getAccountMetadata(id: UserId): Triple<Long, Long, Boolean>? = null
    override suspend fun confirmUniqueCredentials(credentials: UserCredentials, excludeUserId: UserId?): UserCredentials = credentials
    override suspend fun upsertAccount(
        id: UserId?,
        username: String?,
        email: Email?,
        passwordHash: String?,
        status: UserStatus?,
        updatePassword: Boolean?,
    ): UserId = id ?: UserId(Uuid.generateV7())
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
        school_emis: String?,
        sace_verification: VerificationStatus?,
        persal_verification: VerificationStatus?,
    ) = Unit
    override suspend fun createAccountWithProfile(
        username: String,
        email: Email,
        passwordHash: String,
        firstNames: List<String>,
        familyName: String,
        designation: Designation,
        jurisdiction: Jurisdiction,
        schoolEmis: String?,
    ): UserId = UserId(Uuid.generateV7())
    override suspend fun archiveAll(id: Set<UserId>): Int = 0
    override suspend fun hardDeleteArchived(before: Instant): List<UserId> = emptyList()
}
