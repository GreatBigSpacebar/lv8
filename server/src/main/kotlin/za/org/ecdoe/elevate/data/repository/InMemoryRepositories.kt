package za.org.ecdoe.elevate.data.repository

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import za.org.ecdoe.elevate.Designation
import za.org.ecdoe.elevate.Portfolio
import za.org.ecdoe.elevate.UserCredentials
import za.org.ecdoe.elevate.UserProfile
import za.org.ecdoe.elevate.UserStatus
import za.org.ecdoe.elevate.VerificationStatus
import za.org.ecdoe.elevate.aggregate.User
import za.org.ecdoe.elevate.dto.UserDirectoryPageResponse
import za.org.ecdoe.elevate.rx.DomainEventRecord
import za.org.ecdoe.elevate.security.auth.password.PasswordHashProvider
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

internal data class StoredAccountRecord(
    val user: User,
    val passwordHash: String,
    val tsCreated: Long,
    val tsUpdated: Long,
    val updatePassword: Boolean = false,
)

/**
 * Thread-safe in-memory store used ONLY when ELEVATE_DEMO_MODE=true or inside unit tests.
 */
@OptIn(ExperimentalUuidApi::class)
internal class InMemoryElevateStore(
    passwordHashProvider: PasswordHashProvider,
    seedDemoUsers: Boolean = true,
) {
    val mutex = Mutex()
    val accounts = linkedMapOf<UserId, StoredAccountRecord>()
    val portfolios = linkedMapOf<UserId, Portfolio>()
    val events = mutableListOf<DomainEventRecord>()
    val demoUsersByUsername = mutableMapOf<String, UserId>()

    init {
        if (seedDemoUsers) {
            seed(passwordHashProvider)
        }
    }

    private fun seed(passwordHashProvider: PasswordHashProvider) {
        val now = Clock.System.now().epochSeconds
        val day = 86400L
        val demoPass = System.getenv("ELEVATE_DEMO_PASSWORD")?.takeIf { it.isNotBlank() } ?: "Elevate2027!"
        val demoHash = passwordHashProvider.hashPassword(demoPass)

        val sipho = User(
            id = UserId(Uuid.generateV7()),
            credentials = UserCredentials(Email("sipho.dlamini@ecdoe.org.za"), "sdlamini"),
            profile = UserProfile(
                firstNames = listOf("Sipho", "John"),
                familyName = "Dlamini",
                dateOfBirth = 450748800L,
                ethnicity = Ethnicity.African,
                gender = Gender.Male,
                isDisabled = false,
                designation = Designation.Official,
                saceNumber = "12048912",
                persalNumber = "84920144",
                jurisdiction = EducationJurisdiction.HeadOffice,
                contactNumbers = listOf(Contact("+27825158949"), Contact("0406084200")),
                contactEmails = listOf(Email("s.dlamini.personal@example.org")),
                schoolEmis = null,
                saceVerification = VerificationStatus.Verified,
                persalVerification = VerificationStatus.Verified,
            ),
            status = UserStatus.Active,
        )
        val nandi = User(
            id = UserId(Uuid.generateV7()),
            credentials = UserCredentials(Email("nandi.mokoena@ecdoe.org.za"), "nmokoena"),
            profile = UserProfile(
                firstNames = listOf("Nandi"),
                familyName = "Mokoena",
                dateOfBirth = 619747200L,
                ethnicity = Ethnicity.African,
                gender = Gender.Female,
                isDisabled = false,
                designation = Designation.Educator.DOE,
                saceNumber = "13490122",
                persalNumber = "77219083",
                jurisdiction = EducationJurisdiction.CircuitManagementCenter("East London Central CMC"),
                contactNumbers = listOf(Contact("+27834129004")),
                contactEmails = emptyList(),
                schoolEmis = "200200101",
                saceVerification = VerificationStatus.Verified,
                persalVerification = VerificationStatus.Verified,
            ),
            status = UserStatus.Active,
        )
        val thabo = User(
            id = UserId(Uuid.generateV7()),
            credentials = UserCredentials(Email("thabo.ndlovu@ecdoe.org.za"), "tndlovu"),
            profile = UserProfile(
                firstNames = listOf("Thabo", "Samuel"),
                familyName = "Ndlovu",
                dateOfBirth = 310608000L,
                ethnicity = Ethnicity.African,
                gender = Gender.Male,
                isDisabled = false,
                designation = Designation.Educator.SGB,
                saceNumber = "10884321",
                persalNumber = null, // SGB educator without PERSAL allowed
                jurisdiction = EducationJurisdiction.CircuitManagementCenter("Mbizana CMC"),
                contactNumbers = listOf(Contact("0724418209")),
                contactEmails = emptyList(),
                schoolEmis = "200500203",
                saceVerification = VerificationStatus.Pending,
                persalVerification = VerificationStatus.Unverified,
            ),
            status = UserStatus.Active,
        )
        val priya = User(
            id = UserId(Uuid.generateV7()),
            credentials = UserCredentials(Email("priya.naidoo@ecdoe.org.za"), "pnaidoo"),
            profile = UserProfile(
                firstNames = listOf("Priya", "Devi"),
                familyName = "Naidoo",
                dateOfBirth = 520473600L,
                ethnicity = Ethnicity.Indian,
                gender = Gender.Female,
                isDisabled = true,
                designation = Designation.Official,
                saceNumber = "11982041",
                persalNumber = "81409215",
                jurisdiction = EducationJurisdiction.District.ORTC,
                contactNumbers = listOf(Contact("+27795542108")),
                contactEmails = emptyList(),
                schoolEmis = "200600178",
                saceVerification = VerificationStatus.Verified,
                persalVerification = VerificationStatus.Unverified,
            ),
            status = UserStatus.Locked,
        )
        val pieter = User(
            id = UserId(Uuid.generateV7()),
            credentials = UserCredentials(Email("pieter.adams@ecdoe.org.za"), "padams"),
            profile = UserProfile(
                firstNames = listOf("Pieter", "Willem"),
                familyName = "Adams",
                dateOfBirth = -160272000L,
                ethnicity = Ethnicity.Coloured,
                gender = Gender.Male,
                isDisabled = false,
                designation = Designation.Educator.DOE,
                saceNumber = "09441820",
                persalNumber = "48201944",
                jurisdiction = EducationJurisdiction.District.SB,
                contactNumbers = listOf(Contact("+27827714500")),
                contactEmails = emptyList(),
                schoolEmis = "200400319",
                saceVerification = VerificationStatus.Verified,
                persalVerification = VerificationStatus.Verified,
            ),
            status = UserStatus.Archived,
        )

        accounts[sipho.id] = StoredAccountRecord(sipho, demoHash, now - day * 180, now - day * 3, false)
        accounts[nandi.id] = StoredAccountRecord(nandi, demoHash, now - day * 140, now - day * 11, false)
        accounts[thabo.id] = StoredAccountRecord(thabo, demoHash, now - day * 120, now - day * 7, true)
        accounts[priya.id] = StoredAccountRecord(priya, demoHash, now - day * 200, now - day * 5, false)
        accounts[pieter.id] = StoredAccountRecord(pieter, demoHash, now - day * 420, now - day * 95, false)

        demoUsersByUsername["sdlamini"] = sipho.id
        demoUsersByUsername["nmokoena"] = nandi.id
        demoUsersByUsername["tndlovu"] = thabo.id
        demoUsersByUsername["pnaidoo"] = priya.id
        demoUsersByUsername["padams"] = pieter.id

        portfolios[sipho.id] = Portfolio(
            sipho.id,
            listOf("EC-FND-101", "EC-DIG-102", "EC-CUR-201", "EC-LED-202"),
            listOf("SACE Verified Educator", "District Mentor", "Data Stewardship"),
        )
        portfolios[nandi.id] = Portfolio(
            nandi.id,
            listOf("EC-FND-101", "EC-DIG-102", "EC-CUR-201"),
            listOf("SACE Verified Educator", "Digital Champion"),
        )
        portfolios[thabo.id] = Portfolio(
            thabo.id,
            listOf("EC-FND-101", "EC-INC-203"),
            listOf("SACE Verified Educator", "Inclusive Practice Advocate"),
        )
        portfolios[priya.id] = Portfolio(
            priya.id,
            listOf("EC-FND-101", "EC-CUR-201", "EC-INC-203"),
            listOf("Assessment Moderator", "District Mentor"),
        )
        portfolios[pieter.id] = Portfolio(
            pieter.id,
            listOf("EC-FND-101", "EC-CUR-201"),
            listOf("SACE Verified Educator", "Assessment Moderator"),
        )
    }
}

@OptIn(ExperimentalUuidApi::class)
internal class InMemoryUserRepository(private val store: InMemoryElevateStore) : UserRepository {
    override suspend fun findById(id: UserId): User? = store.mutex.withLock {
        store.accounts[id]?.user
    }

    override suspend fun findByEmail(email: Email): User? = store.mutex.withLock {
        val target = email.normalized()
        store.accounts.values.firstOrNull {
            it.user.credentials.email.normalized() == target
        }?.user
    }

    override suspend fun findByUsername(username: String): User? = store.mutex.withLock {
        store.accounts.values.firstOrNull {
            it.user.credentials.username.equals(username.trim(), ignoreCase = true)
        }?.user
    }

    override suspend fun findByIds(ids: Set<UserId>): List<User> = store.mutex.withLock {
        ids.mapNotNull { store.accounts[it]?.user }
    }

    override suspend fun findByStatus(status: UserStatus, pageSize: Int, page: Int): List<User> =
        store.mutex.withLock {
            store.accounts.values
                .map { it.user }
                .filter { it.status == status }
                .drop(page.coerceAtLeast(0) * pageSize)
                .take(pageSize)
        }

    override suspend fun findDirectory(
        query: String?,
        status: UserStatus?,
        designation: Designation?,
        jurisdiction: String?,
        pageSize: Int,
        page: Int,
    ): UserDirectoryPageResponse = store.mutex.withLock {
        val needle = query?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
        val jurFilter = jurisdiction?.trim()?.takeIf { it.isNotEmpty() }

        val filtered = store.accounts.values.map { it.user }.filter { user ->
            val matchesStatus = status == null || user.status == status
            val matchesDesignation = designation == null || user.profile.designation == designation
            val matchesJurisdiction = jurFilter == null || user.profile.jurisdiction.jurisdiction == jurFilter
            val matchesQuery = needle == null ||
                user.fullName.lowercase().contains(needle) ||
                user.credentials.username.lowercase().contains(needle) ||
                user.credentials.email.value.lowercase().contains(needle) ||
                (user.profile.saceNumber?.lowercase()?.contains(needle) == true) ||
                (user.profile.persalNumber?.lowercase()?.contains(needle) == true)
            matchesStatus && matchesDesignation && matchesJurisdiction && matchesQuery
        }

        val safePageSize = pageSize.coerceIn(1, 1000)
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

    override suspend fun getAccountMetadata(id: UserId): Triple<Long, Long, Boolean>? =
        store.mutex.withLock {
            store.accounts[id]?.let { Triple(it.tsCreated, it.tsUpdated, it.updatePassword) }
        }

    override suspend fun confirmUniqueCredentials(
        credentials: UserCredentials,
        excludeUserId: UserId?,
    ): UserCredentials = store.mutex.withLock {
        val targetEmail = credentials.email.normalized()
        val targetUsername = credentials.username.trim().lowercase()

        for ((id, rec) in store.accounts) {
            if (id == excludeUserId) continue
            if (rec.user.credentials.username.lowercase() == targetUsername) {
                throw UserDomainError.UsernameAlreadyExists(credentials.username)
            }
            if (rec.user.credentials.email.normalized() == targetEmail ||
                rec.user.profile.contactEmails.any { it.normalized() == targetEmail }
            ) {
                throw UserDomainError.EmailAlreadyExists(credentials.email)
            }
        }
        credentials
    }

    override suspend fun upsertAccount(
        id: UserId?,
        username: String?,
        email: Email?,
        passwordHash: String?,
        status: UserStatus?,
        updatePassword: Boolean?,
    ): UserId = store.mutex.withLock {
        val now = Clock.System.now().epochSeconds
        val targetId = id ?: UserId(Uuid.generateV7())
        val existing = store.accounts[targetId]

        if (existing != null) {
            val updatedUser = existing.user.copy(
                credentials = existing.user.credentials.copy(
                    username = username?.trim() ?: existing.user.credentials.username,
                    email = email?.let { Email(it.normalized()) } ?: existing.user.credentials.email,
                ),
                status = status ?: existing.user.status,
            )
            store.accounts[targetId] = existing.copy(
                user = updatedUser,
                passwordHash = passwordHash ?: existing.passwordHash,
                tsUpdated = now,
                updatePassword = updatePassword ?: existing.updatePassword,
            )
        } else {
            require(email != null) { "Email is required when creating a new account." }
            require(username != null) { "Username is required when creating a new account." }
            require(passwordHash != null) { "Password hash is required when creating a new account." }

            val newUser = User(
                id = targetId,
                credentials = UserCredentials(email = Email(email.normalized()), username = username.trim()),
                profile = UserProfile.default(),
                status = status ?: UserStatus.Active,
            )
            store.accounts[targetId] = StoredAccountRecord(
                user = newUser,
                passwordHash = passwordHash,
                tsCreated = now,
                tsUpdated = now,
                updatePassword = updatePassword ?: false,
            )
        }
        targetId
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
        school_emis: String?,
        sace_verification: VerificationStatus?,
        persal_verification: VerificationStatus?,
    ) = store.mutex.withLock {
        val existing = store.accounts[userId]
            ?: throw IllegalArgumentException("Attempting to create profile for an account that does not exist.")

        if (!sace_number.isNullOrBlank()) {
            val conflict = store.accounts.any { (id, rec) ->
                id != userId && rec.user.profile.saceNumber == sace_number
            }
            if (conflict) throw UserDomainError.IdentifierAlreadyExists("SACE number", sace_number)
        }
        if (!persal_number.isNullOrBlank()) {
            val conflict = store.accounts.any { (id, rec) ->
                id != userId && rec.user.profile.persalNumber == persal_number
            }
            if (conflict) throw UserDomainError.IdentifierAlreadyExists("PERSAL number", persal_number)
        }

        val updatedUser = existing.user.withUpdatedProfile(
            firstNames = firstNames,
            familyName = familyName,
            dateOfBirth = date_of_birth,
            ethnicity = ethnicity,
            gender = gender,
            isDisabled = is_disabled,
            designation = designation,
            saceNumber = if (sace_number != null) sace_number.ifBlank { null } else existing.user.profile.saceNumber,
            persalNumber = if (persal_number != null) persal_number.ifBlank { null } else existing.user.profile.persalNumber,
            jurisdiction = jurisdiction,
            contactNumbers = contacts,
            contactEmails = emails,
            schoolEmis = if (school_emis != null) school_emis.ifBlank { null } else existing.user.profile.schoolEmis,
            saceVerification = sace_verification,
            persalVerification = persal_verification,
        )
        store.accounts[userId] = existing.copy(
            user = updatedUser,
            tsUpdated = Clock.System.now().epochSeconds,
        )
    }

    override suspend fun createAccountWithProfile(
        username: String,
        email: Email,
        passwordHash: String,
        firstNames: List<String>,
        familyName: String,
        designation: Designation,
        jurisdiction: Jurisdiction,
        schoolEmis: String?,
    ): UserId = store.mutex.withLock {
        val now = Clock.System.now().epochSeconds
        val newId = UserId(Uuid.generateV7())
        val newUser = User(
            id = newId,
            credentials = UserCredentials(email = Email(email.normalized()), username = username.trim()),
            profile = UserProfile.default().copy(
                firstNames = firstNames,
                familyName = familyName,
                designation = designation,
                jurisdiction = jurisdiction,
                schoolEmis = schoolEmis?.ifBlank { null },
            ),
            status = UserStatus.Active,
        )
        store.accounts[newId] = StoredAccountRecord(newUser, passwordHash, now, now, false)
        store.portfolios[newId] = Portfolio(newId, emptyList(), emptyList())
        newId
    }

    override suspend fun archiveAll(id: Set<UserId>): Int = store.mutex.withLock {
        val now = Clock.System.now().epochSeconds
        var count = 0
        for (uid in id) {
            val rec = store.accounts[uid] ?: continue
            if (rec.user.status != UserStatus.Archived) {
                store.accounts[uid] = rec.copy(
                    user = rec.user.withUpdatedStatus(UserStatus.Archived),
                    tsUpdated = now,
                )
                count++
            }
        }
        count
    }

    override suspend fun hardDeleteArchived(before: Instant): List<UserId> = store.mutex.withLock {
        val cutoff = before.epochSeconds
        val toDelete = store.accounts.entries
            .filter { it.value.user.status == UserStatus.Archived && it.value.tsUpdated < cutoff }
            .map { it.key }
        for (uid in toDelete) {
            store.accounts.remove(uid)
            store.portfolios.remove(uid)
        }
        toDelete
    }
}

internal class InMemoryAuthRepository(private val store: InMemoryElevateStore) : AuthRepository {
    override suspend fun getPasswordHash(id: UserId): String? = store.mutex.withLock {
        store.accounts[id]?.passwordHash
    }

    override suspend fun getPasswordHash(username: String): String? = store.mutex.withLock {
        store.accounts.values.firstOrNull {
            it.user.credentials.username.equals(username.trim(), ignoreCase = true)
        }?.passwordHash
    }

    override suspend fun getPasswordHash(email: Email): String? = store.mutex.withLock {
        val norm = email.normalized()
        store.accounts.values.firstOrNull {
            it.user.credentials.email.normalized() == norm
        }?.passwordHash
    }

    override suspend fun getAccountStatus(id: UserId): UserStatus? = store.mutex.withLock {
        store.accounts[id]?.user?.status
    }

    override suspend fun isPasswordUpdateRequired(id: UserId): Boolean = store.mutex.withLock {
        store.accounts[id]?.updatePassword ?: false
    }

    override suspend fun updatePasswordHash(id: UserId, hash: String, clearResetFlag: Boolean) =
        store.mutex.withLock {
            val existing = store.accounts[id] ?: return@withLock
            store.accounts[id] = existing.copy(
                passwordHash = hash,
                updatePassword = if (clearResetFlag) false else existing.updatePassword,
                tsUpdated = Clock.System.now().epochSeconds,
            )
        }

    override suspend fun setAccountStatus(id: UserId, status: UserStatus) = store.mutex.withLock {
        val existing = store.accounts[id] ?: return@withLock
        store.accounts[id] = existing.copy(
            user = existing.user.withUpdatedStatus(status),
            tsUpdated = Clock.System.now().epochSeconds,
        )
    }

    override suspend fun <R> execute(block: suspend AuthRepository.() -> R): R = block()
}

internal class InMemoryPortfolioRepository(private val store: InMemoryElevateStore) : PortfolioRepository {
    override suspend fun getByUserId(userId: UserId): Portfolio = store.mutex.withLock {
        store.portfolios[userId] ?: Portfolio(userId, emptyList(), emptyList())
    }

    override suspend fun save(portfolio: Portfolio) = store.mutex.withLock {
        store.portfolios[portfolio.userId] = portfolio
    }
}

@OptIn(ExperimentalUuidApi::class)
internal class InMemoryDomainEventRepository(private val store: InMemoryElevateStore) : DomainEventRepository {
    override suspend fun append(type: String, userId: UserId, summary: String, detail: String?) =
        store.mutex.withLock {
            store.events.add(
                0,
                DomainEventRecord(
                    id = Uuid.generateV7().toString(),
                    type = type,
                    userId = userId.toString(),
                    timestamp = Clock.System.now().epochSeconds,
                    summary = summary.take(255),
                    detail = detail?.take(255),
                ),
            )
        }

    override suspend fun listRecent(limit: Int, typeFilter: String?): List<DomainEventRecord> =
        store.mutex.withLock {
            store.events
                .filter { typeFilter.isNullOrBlank() || it.type == typeFilter }
                .take(limit.coerceIn(1, 200))
        }
}
