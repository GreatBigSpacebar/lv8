package za.org.ecdoe.elevate.state

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import za.org.ecdoe.elevate.Designation
import za.org.ecdoe.elevate.ElevateCatalog
import za.org.ecdoe.elevate.Portfolio
import za.org.ecdoe.elevate.UserCredentials
import za.org.ecdoe.elevate.UserProfile
import za.org.ecdoe.elevate.UserStatus
import za.org.ecdoe.elevate.aggregate.User
import za.org.ecdoe.elevate.rx.DomainEventRecord
import za.org.ecdoe.elevate.throwable.UserDomainError
import za.org.ecdoe.elevate.value.Contact
import za.org.ecdoe.elevate.value.EducationJurisdiction
import za.org.ecdoe.elevate.value.Email
import za.org.ecdoe.elevate.value.Ethnicity
import za.org.ecdoe.elevate.value.Gender
import za.org.ecdoe.elevate.value.UserId
import kotlin.time.Clock
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

enum class ElevateTab(val label: String) {
    Overview("Overview"),
    Directory("Directory"),
    Profile("Profile"),
    Portfolio("Portfolio"),
    Activity("Activity"),
}

enum class AuthMode { SignIn, SignUp, ForgotPassword }

data class ElevateUiState(
    val users: List<User> = emptyList(),
    val portfolios: Map<UserId, Portfolio> = emptyMap(),
    val events: List<DomainEventRecord> = emptyList(),
    val currentUserId: UserId? = null,
    val selectedUserId: UserId? = null,
    val activeTab: ElevateTab = ElevateTab.Overview,
    val authMode: AuthMode = AuthMode.SignIn,
    val message: String? = null,
    val error: String? = null,
) {
    val currentUser: User?
        get() = users.find { it.id == currentUserId }

    val selectedUser: User?
        get() = users.find { it.id == selectedUserId } ?: currentUser

    fun portfolioOf(userId: UserId): Portfolio =
        portfolios[userId] ?: Portfolio(userId, emptyList(), emptyList())
}

@OptIn(ExperimentalUuidApi::class)
class ElevateStateHolder {
    private val _state = MutableStateFlow(seedInitialState())
    val state: StateFlow<ElevateUiState> = _state.asStateFlow()

    fun clearFeedback() {
        _state.update { it.copy(message = null, error = null) }
    }

    fun setAuthMode(mode: AuthMode) {
        _state.update { it.copy(authMode = mode, error = null, message = null) }
    }

    fun selectTab(tab: ElevateTab) {
        _state.update { it.copy(activeTab = tab, error = null, message = null) }
    }

    fun openUserProfile(userId: UserId) {
        _state.update { it.copy(selectedUserId = userId, activeTab = ElevateTab.Profile, error = null) }
    }

    fun openUserPortfolio(userId: UserId) {
        _state.update { it.copy(selectedUserId = userId, activeTab = ElevateTab.Portfolio, error = null) }
    }

    fun signIn(identifier: String, password: String) {
        val key = identifier.trim().lowercase()
        val current = _state.value
        val user = current.users.find {
            it.credentials.username.lowercase() == key || it.credentials.email.value.lowercase() == key
        }

        if (user == null || password.length < 6) {
            _state.update { it.copy(error = "Invalid username/email or password (min 6 chars).") }
            return
        }

        when (user.status) {
            UserStatus.Locked,
            UserStatus.Suspended,
            UserStatus.Deleted -> {
                _state.update { it.copy(error = UserDomainError.AccountRestricted(user.status).message) }
                return
            }
            UserStatus.Active,
            UserStatus.Archived -> Unit
        }

        _state.update {
            it.copy(
                currentUserId = user.id,
                selectedUserId = user.id,
                activeTab = ElevateTab.Overview,
                error = null,
                message = if (user.isArchived()) {
                    "Signed in in recovery mode. Archived profile is read-only."
                } else {
                    "Welcome back, ${user.firstName}."
                },
            )
        }
    }

    fun signUp(
        username: String,
        emailStr: String,
        password: String,
        firstName: String,
        familyName: String,
    ) {
        runCatching {
            val cleanUser = username.trim()
            val email = Email(emailStr.trim())
            require(cleanUser.isNotBlank() && cleanUser.length <= 64) {
                "Username must be 1–64 characters."
            }
            require(password.length >= 6) { "Password must be at least 6 characters." }
            require(firstName.trim().length <= UserProfile.FirstNameMaxLength) {
                "First name cannot exceed ${UserProfile.FirstNameMaxLength} characters."
            }
            require(familyName.trim().length <= UserProfile.FamilyNameMaxLength) {
                "Family name cannot exceed ${UserProfile.FamilyNameMaxLength} characters."
            }

            val existing = _state.value.users
            if (existing.any { it.credentials.username.equals(cleanUser, ignoreCase = true) }) {
                throw UserDomainError.UsernameAlreadyExists(cleanUser)
            }
            if (existing.any { it.credentials.email.value.equals(email.value, ignoreCase = true) }) {
                throw UserDomainError.EmailAlreadyExists(email)
            }

            val newUser = User(
                id = UserId(Uuid.generateV7()),
                credentials = UserCredentials(email = email, username = cleanUser),
                profile = UserProfile.default().copy(
                    firstNames = listOf(firstName.trim().ifBlank { cleanUser }),
                    familyName = familyName.trim(),
                    jurisdiction = EducationJurisdiction.District.BCM,
                    designation = Designation.Educator.DOE,
                ),
                status = UserStatus.Active,
            )

            _state.update {
                it.copy(
                    users = listOf(newUser) + it.users,
                    portfolios = it.portfolios + (newUser.id to Portfolio(newUser.id, emptyList(), emptyList())),
                    events = listOf(
                        DomainEventRecord(
                            id = Uuid.generateV7().toString(),
                            type = "UserRegistered",
                            userId = newUser.id.toString(),
                            timestamp = Clock.System.now().epochSeconds,
                            summary = "Account ${newUser.credentials.username} registered",
                            detail = newUser.credentials.email.value,
                        ),
                    ) + it.events,
                    currentUserId = newUser.id,
                    selectedUserId = newUser.id,
                    activeTab = ElevateTab.Profile,
                    error = null,
                    message = "Account created for ${newUser.credentials.username}.",
                )
            }
        }.onFailure { err ->
            _state.update { it.copy(error = err.message ?: "Unable to create account.") }
        }
    }

    fun signOut() {
        _state.update {
            it.copy(
                currentUserId = null,
                selectedUserId = null,
                authMode = AuthMode.SignIn,
                error = null,
                message = "Signed out.",
            )
        }
    }

    fun updateProfile(
        userId: UserId,
        firstNames: List<String>,
        familyName: String,
        designation: Designation,
        jurisdiction: EducationJurisdiction,
        saceNumber: String?,
        persalNumber: String?,
        newContact: String?,
    ) {
        runCatching {
            val target = _state.value.users.find { it.id == userId }
                ?: throw UserDomainError.UserNotFound(userId)

            if (target.isArchived()) throw UserDomainError.ArchivedProfileLocked(userId)

            val updatedContacts = if (!newContact.isNullOrBlank()) {
                val validated = Contact(newContact.trim())
                (target.profile.contactNumbers + validated).distinct()
            } else {
                target.profile.contactNumbers
            }

            val updatedUser = target.withUpdatedProfile(
                firstNames = firstNames,
                familyName = familyName,
                designation = designation,
                jurisdiction = jurisdiction,
                saceNumber = saceNumber?.ifBlank { null },
                persalNumber = persalNumber?.ifBlank { null },
                contactNumbers = updatedContacts,
            )

            val now = Clock.System.now().epochSeconds
            val newEvents = buildList {
                add(
                    DomainEventRecord(
                        id = Uuid.generateV7().toString(),
                        type = "UserProfileUpdated",
                        userId = userId.toString(),
                        timestamp = now,
                        summary = "Profile updated for ${updatedUser.fullName}",
                        detail = updatedUser.profile.jurisdiction.jurisdiction,
                    ),
                )
                if (!newContact.isNullOrBlank() && updatedContacts.size > target.profile.contactNumbers.size) {
                    add(
                        DomainEventRecord(
                            id = Uuid.generateV7().toString(),
                            type = "UserContactAdded",
                            userId = userId.toString(),
                            timestamp = now,
                            summary = "Contact number added for ${updatedUser.fullName}",
                            detail = newContact.trim(),
                        ),
                    )
                }
            }

            _state.update {
                it.copy(
                    users = it.users.map { u -> if (u.id == userId) updatedUser else u },
                    events = newEvents + it.events,
                    error = null,
                    message = "Profile saved.",
                )
            }
        }.onFailure { err ->
            _state.update { it.copy(error = err.message ?: "Unable to update profile.") }
        }
    }

    fun updateStatus(userId: UserId, status: UserStatus) {
        val target = _state.value.users.find { it.id == userId } ?: return
        if (target.status == status) return

        val updated = target.withUpdatedStatus(status)
        _state.update {
            it.copy(
                users = it.users.map { u -> if (u.id == userId) updated else u },
                events = listOf(
                    DomainEventRecord(
                        id = Uuid.generateV7().toString(),
                        type = "UserStatusChanged",
                        userId = userId.toString(),
                        timestamp = Clock.System.now().epochSeconds,
                        summary = "Account status changed from ${target.status} to $status for ${target.credentials.username}",
                    ),
                ) + it.events,
                error = null,
                message = "Status updated to $status.",
            )
        }
    }

    fun awardCertificate(userId: UserId, code: String) {
        val target = _state.value.users.find { it.id == userId } ?: return
        val cert = ElevateCatalog.findCertificate(code) ?: return
        val portfolio = _state.value.portfolioOf(userId)
        val missing = ElevateCatalog.missingPrerequisites(portfolio, cert)
        if (missing.isNotEmpty()) {
            _state.update { it.copy(error = UserDomainError.PrerequisiteNotMet(code, missing).message) }
            return
        }
        val updated = portfolio.copy(certificates = (portfolio.certificates + code).distinct())
        _state.update {
            it.copy(
                portfolios = it.portfolios + (userId to updated),
                events = listOf(
                    DomainEventRecord(
                        id = Uuid.generateV7().toString(),
                        type = "CertificateAwarded",
                        userId = userId.toString(),
                        timestamp = Clock.System.now().epochSeconds,
                        summary = "Certificate $code awarded to ${target.fullName}",
                        detail = cert.name,
                    ),
                ) + it.events,
                error = null,
                message = "Certificate $code awarded.",
            )
        }
    }

    fun revokeCertificate(userId: UserId, code: String) {
        val portfolio = _state.value.portfolioOf(userId)
        val updated = portfolio.copy(certificates = portfolio.certificates - code)
        _state.update {
            it.copy(
                portfolios = it.portfolios + (userId to updated),
                error = null,
                message = "Certificate $code revoked.",
            )
        }
    }

    fun toggleBadge(userId: UserId, badgeName: String) {
        val portfolio = _state.value.portfolioOf(userId)
        val hasBadge = badgeName in portfolio.badges
        val updated = portfolio.copy(
            badges = if (hasBadge) portfolio.badges - badgeName else portfolio.badges + badgeName,
        )
        _state.update {
            it.copy(
                portfolios = it.portfolios + (userId to updated),
                error = null,
                message = if (hasBadge) "Badge revoked." else "Badge awarded.",
            )
        }
    }

    private fun seedInitialState(): ElevateUiState {
        val now = Clock.System.now().epochSeconds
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
                contactNumbers = listOf(Contact("+27825158949")),
                contactEmails = emptyList(),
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
                jurisdiction = EducationJurisdiction.District.BCM,
                contactNumbers = listOf(Contact("+27834129004")),
                contactEmails = emptyList(),
            ),
            status = UserStatus.Active,
        )
        val pieter = User(
            id = UserId(Uuid.generateV7()),
            credentials = UserCredentials(Email("pieter.adams@ecdoe.org.za"), "padams"),
            profile = UserProfile(
                firstNames = listOf("Pieter"),
                familyName = "Adams",
                dateOfBirth = -160272000L,
                ethnicity = Ethnicity.Coloured,
                gender = Gender.Male,
                isDisabled = false,
                designation = Designation.Educator.DOE,
                saceNumber = "09441820",
                persalNumber = "48201944",
                jurisdiction = EducationJurisdiction.District.SB,
                contactNumbers = emptyList(),
                contactEmails = emptyList(),
            ),
            status = UserStatus.Archived,
        )

        return ElevateUiState(
            users = listOf(sipho, nandi, pieter),
            portfolios = mapOf(
                sipho.id to Portfolio(sipho.id, listOf("EC-FND-101", "EC-DIG-102", "EC-CUR-201"), listOf("SACE Verified Educator", "District Mentor")),
                nandi.id to Portfolio(nandi.id, listOf("EC-FND-101", "EC-DIG-102"), listOf("Digital Champion")),
                pieter.id to Portfolio(pieter.id, listOf("EC-FND-101"), listOf("SACE Verified Educator")),
            ),
            events = listOf(
                DomainEventRecord(
                    id = Uuid.generateV7().toString(),
                    type = "CertificateAwarded",
                    userId = sipho.id.toString(),
                    timestamp = now - 86400L,
                    summary = "Certificate EC-CUR-201 awarded to Sipho John Dlamini",
                    detail = "CAPS Assessment Moderation",
                ),
            ),
        )
    }
}
