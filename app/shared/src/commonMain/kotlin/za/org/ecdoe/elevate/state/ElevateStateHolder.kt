package za.org.ecdoe.elevate.state

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import za.org.ecdoe.elevate.AccountLifecycle
import za.org.ecdoe.elevate.Designation
import za.org.ecdoe.elevate.ElevateCatalog
import za.org.ecdoe.elevate.Portfolio
import za.org.ecdoe.elevate.UserCredentials
import za.org.ecdoe.elevate.UserProfile
import za.org.ecdoe.elevate.UserStatus
import za.org.ecdoe.elevate.VerificationStatus
import za.org.ecdoe.elevate.aggregate.User
import za.org.ecdoe.elevate.auth.AuditLogEntry
import za.org.ecdoe.elevate.auth.DefaultRoles
import za.org.ecdoe.elevate.auth.Grant
import za.org.ecdoe.elevate.auth.PermissionScope
import za.org.ecdoe.elevate.auth.PermissionTarget
import za.org.ecdoe.elevate.auth.RoleAssignment
import za.org.ecdoe.elevate.auth.RoleKey
import za.org.ecdoe.elevate.auth.SignupMode
import za.org.ecdoe.elevate.auth.can
import za.org.ecdoe.elevate.dto.InviteSummaryDto
import za.org.ecdoe.elevate.learning.AwardKind
import za.org.ecdoe.elevate.learning.AwardRecord
import za.org.ecdoe.elevate.learning.AwardStatus
import za.org.ecdoe.elevate.learning.CptdActivityType
import za.org.ecdoe.elevate.learning.CptdCycleSummary
import za.org.ecdoe.elevate.learning.CredentialVerificationResponse
import za.org.ecdoe.elevate.learning.Enrollment
import za.org.ecdoe.elevate.learning.EnrollmentStatus
import za.org.ecdoe.elevate.learning.EvidenceStatus
import za.org.ecdoe.elevate.learning.EvidenceSubmission
import za.org.ecdoe.elevate.learning.Programme
import za.org.ecdoe.elevate.learning.WorkshopSession
import za.org.ecdoe.elevate.reporting.ReportingPrivacy
import za.org.ecdoe.elevate.reporting.SuppressedBucket
import za.org.ecdoe.elevate.rx.DomainEventRecord
import za.org.ecdoe.elevate.throwable.UserDomainError
import za.org.ecdoe.elevate.ui.components.AsyncState
import za.org.ecdoe.elevate.value.Contact
import za.org.ecdoe.elevate.value.EcdoeGeography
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
    Learning("Learning"),
    Directory("Directory"),
    Profile("Profile"),
    Portfolio("Portfolio"),
    Reports("Reports"),
    Admin("Admin"),
    Activity("Activity"),
}

enum class AuthMode { SignIn, SignUp, ResetPassword }

data class OfflineQueuePreview(
    val clientRequestId: String,
    val label: String,
    val status: String,
)

data class ElevateUiState(
    val loadState: AsyncState<Unit> = AsyncState.Ready(Unit),
    val isSubmitting: Boolean = false,
    val signupMode: SignupMode = SignupMode.TOKEN_ONLY,
    val users: List<User> = emptyList(),
    val portfolios: Map<UserId, Portfolio> = emptyMap(),
    val awards: List<AwardRecord> = emptyList(),
    val rolesByUser: Map<UserId, List<RoleAssignment>> = emptyMap(),
    val programmes: List<Programme> = emptyList(),
    val sessions: List<WorkshopSession> = emptyList(),
    val enrollments: List<Enrollment> = emptyList(),
    val evidenceSubmissions: List<EvidenceSubmission> = emptyList(),
    val invites: List<InviteSummaryDto> = emptyList(),
    val auditLogs: List<AuditLogEntry> = emptyList(),
    val events: List<DomainEventRecord> = emptyList(),
    val offlineQueue: List<OfflineQueuePreview> = emptyList(),
    val lastVerification: CredentialVerificationResponse? = null,
    val currentUserId: UserId? = null,
    val selectedUserId: UserId? = null,
    val activeTab: ElevateTab = ElevateTab.Overview,
    val authMode: AuthMode = AuthMode.SignIn,
    val message: String? = null,
    val error: String? = null,
    val errorRequestId: String? = null,
) {
    val currentUser: User?
        get() = users.find { it.id == currentUserId }

    val selectedUser: User?
        get() = users.find { it.id == selectedUserId } ?: currentUser

    fun portfolioOf(userId: UserId): Portfolio =
        portfolios[userId] ?: Portfolio(userId, emptyList(), emptyList())

    fun rolesOf(userId: UserId): List<RoleAssignment> =
        rolesByUser[userId].orEmpty()

    fun hasGrant(grant: Grant, target: PermissionTarget = PermissionTarget()): Boolean {
        val actor = currentUserId ?: return false
        return can(actor, grant, target, emptyList(), rolesOf(actor))
    }

    fun cptdSummaryOf(userId: UserId): CptdCycleSummary {
        val now = Clock.System.now().epochSeconds
        val threeYears = 3L * 365L * 86400L
        val active = awards.filter {
            it.userId == userId.toString() && it.status == AwardStatus.Active && it.issuedAt >= now - threeYears
        }
        val t1 = active.filter { it.activityType == CptdActivityType.Type1TeacherInitiated }.sumOf { it.points }
        val t2 = active.filter { it.activityType == CptdActivityType.Type2SchoolInitiated }.sumOf { it.points }
        val t3 = active.filter { it.activityType == null || it.activityType == CptdActivityType.Type3ExternallyInitiated }.sumOf { it.points }
        return CptdCycleSummary(
            userId = userId.toString(),
            cycleStartEpoch = now - threeYears,
            cycleEndEpoch = now,
            totalPoints = t1 + t2 + t3,
            type1Points = t1,
            type2Points = t2,
            type3Points = t3,
        )
    }

    fun equityBucketsByGender(): List<SuppressedBucket> =
        users.groupBy { it.profile.gender.name }.map { ReportingPrivacy.suppress(it.key, it.value.size) }

    fun equityBucketsByEthnicity(): List<SuppressedBucket> =
        users.groupBy { it.profile.ethnicity.name }.map { ReportingPrivacy.suppress(it.key, it.value.size) }
}

@OptIn(ExperimentalUuidApi::class)
class ElevateStateHolder {
    private val _state = MutableStateFlow(seedInitialState())
    val state: StateFlow<ElevateUiState> = _state.asStateFlow()

    fun clearFeedback() {
        _state.update { it.copy(message = null, error = null, errorRequestId = null) }
    }

    fun setAuthMode(mode: AuthMode) {
        _state.update { it.copy(authMode = mode, error = null, errorRequestId = null, message = null) }
    }

    fun selectTab(tab: ElevateTab) {
        _state.update { it.copy(activeTab = tab, error = null, errorRequestId = null, message = null) }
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
            it.credentials.username.lowercase() == key || it.credentials.email.normalized() == key
        }
        if (user == null || password.length < 8) {
            setError("Invalid username/email or password (min 8 characters).")
            return
        }
        when (user.status) {
            UserStatus.Locked, UserStatus.Suspended, UserStatus.Deleted -> {
                setError(UserDomainError.AccountRestricted(user.status).message ?: "Account restricted.")
                return
            }
            UserStatus.Active, UserStatus.Archived -> Unit
        }

        _state.update {
            it.copy(
                currentUserId = user.id,
                selectedUserId = user.id,
                activeTab = ElevateTab.Overview,
                error = null,
                errorRequestId = null,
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
        schoolEmis: String?,
        inviteToken: String?,
    ) {
        runCatching {
            val cleanUser = username.trim()
            val email = Email(emailStr.trim())
            require(cleanUser.isNotBlank() && cleanUser.length <= 64) { "Username must be 1–64 characters." }
            require(password.length >= 8) { "Password must be at least 8 characters." }
            require(firstName.trim().length <= UserProfile.FirstNameMaxLength) {
                "First name cannot exceed ${UserProfile.FirstNameMaxLength} characters."
            }
            require(familyName.trim().length <= UserProfile.FamilyNameMaxLength) {
                "Family name cannot exceed ${UserProfile.FamilyNameMaxLength} characters."
            }
            if (!schoolEmis.isNullOrBlank()) {
                require(EcdoeGeography.findSchoolByEmis(schoolEmis) != null) {
                    "Unknown school EMIS number: $schoolEmis"
                }
            }

            val st = _state.value
            if (st.signupMode == SignupMode.TOKEN_ONLY && inviteToken.isNullOrBlank()) {
                throw UserDomainError.InviteInvalid()
            }
            if (st.users.any { it.credentials.username.equals(cleanUser, ignoreCase = true) }) {
                throw UserDomainError.UsernameAlreadyExists(cleanUser)
            }
            if (st.users.any { it.credentials.email.normalized() == email.normalized() }) {
                throw UserDomainError.EmailAlreadyExists(email)
            }

            val newUser = User(
                id = UserId(Uuid.generateV7()),
                credentials = UserCredentials(email = Email(email.normalized()), username = cleanUser),
                profile = UserProfile.default().copy(
                    firstNames = listOf(firstName.trim().ifBlank { cleanUser }),
                    familyName = familyName.trim(),
                    jurisdiction = EducationJurisdiction.CircuitManagementCenter("East London Central CMC"),
                    designation = Designation.Educator.DOE,
                    schoolEmis = schoolEmis?.trim()?.ifBlank { null },
                ),
                status = UserStatus.Active,
            )

            _state.update {
                it.copy(
                    users = listOf(newUser) + it.users,
                    portfolios = it.portfolios + (newUser.id to Portfolio(newUser.id, emptyList(), emptyList())),
                    rolesByUser = it.rolesByUser + (newUser.id to listOf(RoleAssignment(DefaultRoles.educator, PermissionScope.Self(newUser.id.toString())))),
                    auditLogs = listOf(auditEntry(newUser.id, "account.registered", "user", newUser.id.toString())) + it.auditLogs,
                    events = listOf(eventRecord("UserRegistered", newUser.id, "Account ${newUser.credentials.username} registered", email.normalized())) + it.events,
                    currentUserId = newUser.id,
                    selectedUserId = newUser.id,
                    activeTab = ElevateTab.Profile,
                    error = null,
                    errorRequestId = null,
                    message = "Account created for ${newUser.credentials.username}. Verify your email before full access.",
                )
            }
        }.onFailure { err ->
            setError(err.message ?: "Unable to create account.")
        }
    }

    fun requestPasswordResetLink(emailStr: String) {
        runCatching {
            val email = Email(emailStr.trim())
            _state.update {
                it.copy(
                    error = null,
                    message = "If an account exists for ${email.normalized()}, a single-use expiring reset link was queued. Unauthenticated direct resets remain disabled.",
                )
            }
        }.onFailure { err ->
            setError(err.message ?: "Enter a valid email address.")
        }
    }

    fun signOut() {
        _state.update {
            it.copy(
                currentUserId = null,
                selectedUserId = null,
                authMode = AuthMode.SignIn,
                error = null,
                errorRequestId = null,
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
        schoolEmis: String?,
        newContact: String?,
    ) {
        runCatching {
            val target = _state.value.users.find { it.id == userId } ?: throw UserDomainError.UserNotFound(userId)
            if (target.isArchived()) throw UserDomainError.ArchivedProfileLocked(userId)
            if (!schoolEmis.isNullOrBlank()) {
                require(EcdoeGeography.findSchoolByEmis(schoolEmis) != null) { "Unknown EMIS number." }
            }
            val updatedContacts = if (!newContact.isNullOrBlank()) {
                (target.profile.contactNumbers + Contact(newContact.trim())).distinct()
            } else target.profile.contactNumbers

            val saceChanged = saceNumber?.ifBlank { null } != target.profile.saceNumber
            val persalChanged = persalNumber?.ifBlank { null } != target.profile.persalNumber

            val updatedUser = target.withUpdatedProfile(
                firstNames = firstNames,
                familyName = familyName,
                designation = designation,
                jurisdiction = jurisdiction,
                saceNumber = saceNumber?.ifBlank { null },
                persalNumber = persalNumber?.ifBlank { null },
                schoolEmis = schoolEmis?.ifBlank { null },
                contactNumbers = updatedContacts,
                saceVerification = if (saceChanged) {
                    if (saceNumber.isNullOrBlank()) VerificationStatus.Unverified else VerificationStatus.Pending
                } else target.profile.saceVerification,
                persalVerification = if (persalChanged) {
                    if (persalNumber.isNullOrBlank()) VerificationStatus.Unverified else VerificationStatus.Pending
                } else target.profile.persalVerification,
            )

            _state.update {
                it.copy(
                    users = it.users.map { u -> if (u.id == userId) updatedUser else u },
                    events = listOf(eventRecord("UserProfileUpdated", userId, "Profile updated for ${updatedUser.fullName}", updatedUser.profile.jurisdiction.jurisdiction)) + it.events,
                    error = null,
                    message = "Profile saved.",
                )
            }
        }.onFailure { err ->
            setError(err.message ?: "Unable to save profile.")
        }
    }

    fun updateStatus(userId: UserId, status: UserStatus) {
        val target = _state.value.users.find { it.id == userId } ?: return
        if (target.status == status) return
        if (!AccountLifecycle.canTransition(target.status, status)) {
            setError(UserDomainError.InvalidTransition(target.status, status).message ?: "Invalid status change.")
            return
        }
        val updated = target.withUpdatedStatus(status)
        _state.update {
            it.copy(
                users = it.users.map { u -> if (u.id == userId) updated else u },
                auditLogs = listOf(auditEntry(it.currentUserId, "user.status_changed", "user", userId.toString(), "${target.status} -> $status")) + it.auditLogs,
                events = listOf(eventRecord("UserStatusChanged", userId, "Status changed from ${target.status} to $status")) + it.events,
                error = null,
                message = "Status updated to $status.",
            )
        }
    }

    fun reviewIdentifier(userId: UserId, field: String, status: VerificationStatus) {
        val target = _state.value.users.find { it.id == userId } ?: return
        val updated = if (field == "sace") {
            target.withUpdatedProfile(saceVerification = status)
        } else {
            target.withUpdatedProfile(persalVerification = status)
        }
        _state.update {
            it.copy(
                users = it.users.map { u -> if (u.id == userId) updated else u },
                auditLogs = listOf(auditEntry(it.currentUserId, "user.identifier_verification_updated", "user", userId.toString(), "$field=${status.name}")) + it.auditLogs,
                message = "${field.uppercase()} marked $status.",
                error = null,
            )
        }
    }

    fun awardCertificate(userId: UserId, code: String) {
        val target = _state.value.users.find { it.id == userId } ?: return
        val cert = ElevateCatalog.findCertificate(code) ?: return
        val portfolio = _state.value.portfolioOf(userId)
        val missing = ElevateCatalog.missingPrerequisites(portfolio, cert)
        if (missing.isNotEmpty()) {
            setError(UserDomainError.PrerequisiteNotMet(code, missing).message ?: "Prerequisite missing.")
            return
        }
        val vCode = "ELV-${Uuid.generateV7().toString().take(8).uppercase()}"
        val award = AwardRecord(
            id = Uuid.generateV7().toString(),
            userId = userId.toString(),
            kind = AwardKind.Certificate,
            code = cert.code,
            title = cert.name,
            points = cert.cptdPoints,
            activityType = cert.activityType,
            awarderUserId = _state.value.currentUserId?.toString(),
            status = AwardStatus.Active,
            issuedAt = Clock.System.now().epochSeconds,
            verificationCode = vCode,
        )
        val updated = portfolio.copy(certificates = (portfolio.certificates + code).distinct())
        _state.update {
            it.copy(
                portfolios = it.portfolios + (userId to updated),
                awards = listOf(award) + it.awards,
                events = listOf(eventRecord("CertificateAwarded", userId, "Certificate $code awarded to ${target.fullName}", "Code: $vCode")) + it.events,
                auditLogs = listOf(auditEntry(it.currentUserId, "certificate.awarded", "award", award.id, "$code ($vCode)")) + it.auditLogs,
                error = null,
                message = "Awarded $code (Verification: $vCode).",
            )
        }
    }

    fun revokeCertificate(userId: UserId, code: String) {
        val now = Clock.System.now().epochSeconds
        val portfolio = _state.value.portfolioOf(userId)
        val updated = portfolio.copy(certificates = portfolio.certificates - code)
        _state.update {
            it.copy(
                portfolios = it.portfolios + (userId to updated),
                awards = it.awards.map { rec ->
                    if (rec.userId == userId.toString() && rec.code == code && rec.status == AwardStatus.Active) {
                        rec.copy(status = AwardStatus.Revoked, revokedAt = now, revocationReason = "Revoked by administrator")
                    } else rec
                },
                auditLogs = listOf(auditEntry(it.currentUserId, "certificate.revoked", "user", userId.toString(), code)) + it.auditLogs,
                error = null,
                message = "Certificate $code revoked. QR verification now reflects Revoked.",
            )
        }
    }

    fun toggleBadge(userId: UserId, badgeName: String) {
        val portfolio = _state.value.portfolioOf(userId)
        val hasBadge = badgeName in portfolio.badges
        val updated = portfolio.copy(badges = if (hasBadge) portfolio.badges - badgeName else portfolio.badges + badgeName)
        _state.update {
            it.copy(
                portfolios = it.portfolios + (userId to updated),
                error = null,
                message = if (hasBadge) "Badge revoked." else "Badge awarded.",
            )
        }
    }

    fun enrollInSession(sessionId: String) {
        val actor = _state.value.currentUserId ?: return
        val session = _state.value.sessions.find { it.id == sessionId } ?: return
        if (_state.value.enrollments.any { it.sessionId == sessionId && it.userId == actor.toString() }) {
            _state.update { it.copy(message = "Already enrolled in ${session.title}.") }
            return
        }
        val enr = Enrollment(
            id = Uuid.generateV7().toString(),
            sessionId = sessionId,
            programmeId = session.programmeId,
            userId = actor.toString(),
            status = EnrollmentStatus.Enrolled,
            createdAt = Clock.System.now().epochSeconds,
        )
        _state.update {
            it.copy(
                enrollments = listOf(enr) + it.enrollments,
                message = "Enrolled in ${session.title}.",
                error = null,
            )
        }
    }

    fun checkInOfflineSafe(sessionId: String, code: String) {
        val actor = _state.value.currentUserId ?: return
        val session = _state.value.sessions.find { it.id == sessionId } ?: return
        if (!session.checkInCode.equals(code.trim(), ignoreCase = true)) {
            setError("Invalid attendance check-in code.")
            return
        }
        val reqId = Uuid.generateV7().toString()
        _state.update { st ->
            st.copy(
                enrollments = st.enrollments.map { enr ->
                    if (enr.sessionId == sessionId && enr.userId == actor.toString()) {
                        enr.copy(status = EnrollmentStatus.Attended, attendedAt = Clock.System.now().epochSeconds)
                    } else enr
                },
                offlineQueue = listOf(OfflineQueuePreview(reqId, "Check-in: ${session.title}", "synced")) + st.offlineQueue,
                message = "Attendance checked in (idempotent key ${reqId.take(8)}).",
                error = null,
            )
        }
    }

    fun submitEvidence(enrollmentId: String, title: String, reflection: String) {
        val actor = _state.value.currentUserId ?: return
        if (title.isBlank() || reflection.isBlank()) {
            setError("Title and reflection are required.")
            return
        }
        val sub = EvidenceSubmission(
            id = Uuid.generateV7().toString(),
            enrollmentId = enrollmentId,
            userId = actor.toString(),
            title = title.trim(),
            reflection = reflection.trim(),
            status = EvidenceStatus.Pending,
            submittedAt = Clock.System.now().epochSeconds,
        )
        _state.update {
            it.copy(
                evidenceSubmissions = listOf(sub) + it.evidenceSubmissions,
                auditLogs = listOf(auditEntry(actor, "evidence.submitted", "evidence", sub.id, sub.title)) + it.auditLogs,
                message = "Evidence submitted for review.",
                error = null,
            )
        }
    }

    fun reviewEvidence(evidenceId: String, decision: EvidenceStatus) {
        val reviewer = _state.value.currentUserId ?: return
        val sub = _state.value.evidenceSubmissions.find { it.id == evidenceId } ?: return
        if (sub.userId == reviewer.toString()) {
            setError(UserDomainError.SelfReviewBlocked().message ?: "Self-review blocked.")
            return
        }
        val now = Clock.System.now().epochSeconds
        _state.update {
            it.copy(
                evidenceSubmissions = it.evidenceSubmissions.map { row ->
                    if (row.id == evidenceId) row.copy(status = decision, reviewerUserId = reviewer.toString(), reviewedAt = now)
                    else row
                },
                auditLogs = listOf(auditEntry(reviewer, "evidence.reviewed", "evidence", evidenceId, decision.name)) + it.auditLogs,
                message = "Evidence marked $decision.",
                error = null,
            )
        }
        if (decision == EvidenceStatus.Approved) {
            val enrollment = _state.value.enrollments.find { it.id == sub.enrollmentId }
            val programme = _state.value.programmes.find { it.id == enrollment?.programmeId }
            val recipientId = runCatching { UserId.fromString(sub.userId) }.getOrNull()
            if (programme != null && recipientId != null) {
                awardCertificate(recipientId, programme.certificateCode)
            }
        }
    }

    fun verifyCredentialCode(code: String) {
        val award = _state.value.awards.firstOrNull {
            it.verificationCode.equals(code.trim(), ignoreCase = true)
        }
        if (award == null) {
            _state.update { it.copy(lastVerification = null) }
            setError("No credential matches verification code '$code'.")
            return
        }
        val recipientName = _state.value.users.find { it.id.toString() == award.userId }?.fullName ?: "ECDOE Educator"
        _state.update {
            it.copy(
                lastVerification = CredentialVerificationResponse(
                    verificationCode = award.verificationCode,
                    status = award.status,
                    kind = award.kind,
                    code = award.code,
                    title = award.title,
                    recipientDisplayName = recipientName,
                    issuedAt = award.issuedAt,
                    revokedAt = award.revokedAt,
                ),
                error = null,
                message = "Verification result loaded.",
            )
        }
    }

    fun toggleSignupMode() {
        val actor = _state.value.currentUserId ?: return
        val next = if (_state.value.signupMode == SignupMode.TOKEN_ONLY) SignupMode.OPEN else SignupMode.TOKEN_ONLY
        _state.update {
            it.copy(
                signupMode = next,
                auditLogs = listOf(auditEntry(actor, "settings.signup_mode_changed", "setting", "signup_mode", next.name)) + it.auditLogs,
                message = "Signup mode changed to ${next.name}.",
            )
        }
    }

    fun createInvite(emailStr: String) {
        val actor = _state.value.currentUserId ?: return
        runCatching {
            val email = Email(emailStr.trim()).normalized()
            val now = Clock.System.now().epochSeconds
            val invite = InviteSummaryDto(
                id = Uuid.generateV7().toString(),
                email = email,
                status = "pending",
                email_delivery_status = "outbox_dev",
                created_by = actor.toString(),
                created_at = now,
                expires_at = now + 72 * 3600L,
            )
            _state.update {
                it.copy(
                    invites = listOf(invite) + it.invites,
                    auditLogs = listOf(auditEntry(actor, "invite.created", "invite", invite.id, "email=$email, delivery=outbox_dev")) + it.auditLogs,
                    message = "Invitation queued for $email (dev outbox — configure SMTP in production).",
                    error = null,
                )
            }
        }.onFailure { err ->
            setError(err.message ?: "Invalid email address.")
        }
    }

    fun revokeInvite(inviteId: String) {
        val actor = _state.value.currentUserId ?: return
        val now = Clock.System.now().epochSeconds
        _state.update {
            it.copy(
                invites = it.invites.map { inv ->
                    if (inv.id == inviteId) inv.copy(status = "revoked", revoked_at = now) else inv
                },
                auditLogs = listOf(auditEntry(actor, "invite.revoked", "invite", inviteId)) + it.auditLogs,
                message = "Invitation revoked.",
            )
        }
    }

    private fun setError(msg: String) {
        _state.update {
            it.copy(
                error = msg,
                errorRequestId = Uuid.generateV7().toString(),
                message = null,
            )
        }
    }

    private fun auditEntry(
        actor: UserId?,
        action: String,
        targetType: String,
        targetId: String,
        detail: String? = null,
    ) = AuditLogEntry(
        id = Uuid.generateV7().toString(),
        actorUserId = actor?.toString(),
        action = action,
        targetType = targetType,
        targetId = targetId,
        detail = detail,
        tsOccurred = Clock.System.now().epochSeconds,
    )

    private fun eventRecord(
        type: String,
        userId: UserId,
        summary: String,
        detail: String? = null,
    ) = DomainEventRecord(
        id = Uuid.generateV7().toString(),
        type = type,
        userId = userId.toString(),
        timestamp = Clock.System.now().epochSeconds,
        summary = summary,
        detail = detail,
    )

    private fun seedInitialState(): ElevateUiState {
        val now = Clock.System.now().epochSeconds
        val day = 86400L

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
                persalNumber = null, // SGB without PERSAL allowed
                jurisdiction = EducationJurisdiction.CircuitManagementCenter("Mbizana CMC"),
                contactNumbers = listOf(Contact("0724418209")),
                contactEmails = emptyList(),
                schoolEmis = "200500203",
                saceVerification = VerificationStatus.Pending,
                persalVerification = VerificationStatus.Unverified,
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
                schoolEmis = "200400319",
                saceVerification = VerificationStatus.Verified,
                persalVerification = VerificationStatus.Verified,
            ),
            status = UserStatus.Archived,
        )

        val modProg = Programme(
            id = Uuid.generateV7().toString(),
            code = "PRG-CUR-201",
            title = "CAPS Assessment Moderation",
            description = "Calibrating and moderating school-based assessments across circuits.",
            certificateCode = "EC-CUR-201",
            badgeName = "Assessment Moderator",
            activityType = CptdActivityType.Type2SchoolInitiated,
            cptdPoints = 30,
            durationDays = 3,
            saceEndorsed = false,
            requiresEvidence = true,
            districtCode = null,
        )
        val ledProg = Programme(
            id = Uuid.generateV7().toString(),
            code = "PRG-LED-202",
            title = "Circuit Instructional Leadership",
            description = "Six-day SACE-endorsed leadership pathway for instructional coaching.",
            certificateCode = "EC-LED-202",
            badgeName = "District Mentor",
            activityType = CptdActivityType.Type3ExternallyInitiated,
            cptdPoints = 45,
            durationDays = 6,
            saceEndorsed = true,
            requiresEvidence = true,
            districtCode = null,
        )
        val session = WorkshopSession(
            id = Uuid.generateV7().toString(),
            programmeId = modProg.id,
            title = "BCM Term 1 CAPS Moderation Clinic",
            districtCode = "BCM",
            cmcCode = "BCM-ELC",
            facilitatorUserId = nandi.id.toString(),
            startsAt = now + day * 2,
            endsAt = now + day * 5,
            checkInCode = "BCM48219",
            maxParticipants = 50,
        )
        val enr = Enrollment(
            id = Uuid.generateV7().toString(),
            sessionId = session.id,
            programmeId = modProg.id,
            userId = thabo.id.toString(),
            status = EnrollmentStatus.Attended,
            attendedAt = now - day,
            createdAt = now - day * 4,
        )
        val ev = EvidenceSubmission(
            id = Uuid.generateV7().toString(),
            enrollmentId = enr.id,
            userId = thabo.id.toString(),
            title = "Grade 10 Maths SBA Moderation Reflection",
            reflection = "Moderated 12 anonymised scripts against the provincial rubric.",
            fileName = "moderation_reflection.pdf",
            mimeType = "application/pdf",
            fileSizeBytes = 148_200L,
            status = EvidenceStatus.Pending,
            submittedAt = now - 7200L,
        )
        val siphoAwards = listOf(
            AwardRecord(Uuid.generateV7().toString(), sipho.id.toString(), AwardKind.Certificate, "EC-FND-101", "Public Service Orientation & Ethics", 15, CptdActivityType.Type3ExternallyInitiated, sipho.id.toString(), AwardStatus.Active, now - day * 150, "ELV-DEMO101"),
            AwardRecord(Uuid.generateV7().toString(), sipho.id.toString(), AwardKind.Certificate, "EC-CUR-201", "CAPS Assessment Moderation", 30, CptdActivityType.Type2SchoolInitiated, sipho.id.toString(), AwardStatus.Active, now - day * 60, "ELV-DEMO201"),
        )

        return ElevateUiState(
            users = listOf(sipho, nandi, thabo, pieter),
            portfolios = mapOf(
                sipho.id to Portfolio(sipho.id, listOf("EC-FND-101", "EC-DIG-102", "EC-CUR-201"), listOf("SACE Verified Educator", "District Mentor")),
                nandi.id to Portfolio(nandi.id, listOf("EC-FND-101", "EC-DIG-102"), listOf("Digital Champion")),
                thabo.id to Portfolio(thabo.id, listOf("EC-FND-101"), listOf("SACE Verified Educator")),
                pieter.id to Portfolio(pieter.id, listOf("EC-FND-101"), listOf("SACE Verified Educator")),
            ),
            awards = siphoAwards,
            rolesByUser = mapOf(
                sipho.id to listOf(RoleAssignment(DefaultRoles.admin, PermissionScope.Province)),
                nandi.id to listOf(RoleAssignment(DefaultRoles.districtOfficial, PermissionScope.District("BCM"))),
                thabo.id to listOf(RoleAssignment(DefaultRoles.facilitator, PermissionScope.Circuit("ANE-MBZ", "ANE"))),
                pieter.id to listOf(RoleAssignment(DefaultRoles.educator, PermissionScope.Self(pieter.id.toString()))),
            ),
            programmes = listOf(modProg, ledProg),
            sessions = listOf(session),
            enrollments = listOf(enr),
            evidenceSubmissions = listOf(ev),
            auditLogs = listOf(
                auditEntry(sipho.id, "certificate.awarded", "award", siphoAwards.last().id, "EC-CUR-201 (ELV-DEMO201)"),
            ),
            events = listOf(
                eventRecord("CertificateAwarded", sipho.id, "Certificate EC-CUR-201 awarded to Sipho John Dlamini", "ELV-DEMO201"),
            ),
        )
    }
}
