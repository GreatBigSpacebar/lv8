package za.org.ecdoe.elevate.services

import kotlinx.coroutines.sync.withLock
import za.org.ecdoe.elevate.ElevateCatalog
import za.org.ecdoe.elevate.Portfolio
import za.org.ecdoe.elevate.UserStatus
import za.org.ecdoe.elevate.VerificationStatus
import za.org.ecdoe.elevate.aggregate.User
import za.org.ecdoe.elevate.auth.AuditLogEntry
import za.org.ecdoe.elevate.auth.DefaultRoles
import za.org.ecdoe.elevate.auth.DirectGrant
import za.org.ecdoe.elevate.auth.Grant
import za.org.ecdoe.elevate.auth.PermissionScope
import za.org.ecdoe.elevate.auth.PermissionTarget
import za.org.ecdoe.elevate.auth.RoleAssignment
import za.org.ecdoe.elevate.auth.RoleKey
import za.org.ecdoe.elevate.auth.SignupMode
import za.org.ecdoe.elevate.auth.can
import za.org.ecdoe.elevate.data.repository.AccountTokenPurpose
import za.org.ecdoe.elevate.data.repository.ElevatePlatformStore
import za.org.ecdoe.elevate.data.repository.PortfolioRepository
import za.org.ecdoe.elevate.data.repository.StoredAccountActionToken
import za.org.ecdoe.elevate.data.repository.StoredInviteToken
import za.org.ecdoe.elevate.data.repository.StoredPurgeEntry
import za.org.ecdoe.elevate.data.repository.UserRepository
import za.org.ecdoe.elevate.dto.AssignGrantRequest
import za.org.ecdoe.elevate.dto.AssignRoleRequest
import za.org.ecdoe.elevate.dto.CreateInviteRequest
import za.org.ecdoe.elevate.dto.CreateProgrammeRequest
import za.org.ecdoe.elevate.dto.CreateSessionRequest
import za.org.ecdoe.elevate.dto.InviteSummaryDto
import za.org.ecdoe.elevate.dto.OfflineSyncItem
import za.org.ecdoe.elevate.dto.OfflineSyncResultItem
import za.org.ecdoe.elevate.dto.ReviewEvidenceRequest
import za.org.ecdoe.elevate.dto.SubmitEvidenceRequest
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
import za.org.ecdoe.elevate.learning.UploadPolicy
import za.org.ecdoe.elevate.learning.WorkshopSession
import za.org.ecdoe.elevate.reporting.CertificateCoverageRow
import za.org.ecdoe.elevate.reporting.CircuitCoverageRow
import za.org.ecdoe.elevate.reporting.DistrictComplianceReport
import za.org.ecdoe.elevate.reporting.ReportingPrivacy
import za.org.ecdoe.elevate.security.EmailSender
import za.org.ecdoe.elevate.security.MalwareScanner
import za.org.ecdoe.elevate.security.ScanResult
import za.org.ecdoe.elevate.security.TokenCrypto
import za.org.ecdoe.elevate.throwable.UserDomainError
import za.org.ecdoe.elevate.value.EcdoeGeography
import za.org.ecdoe.elevate.value.Email
import za.org.ecdoe.elevate.value.UserId
import kotlin.math.roundToInt
import kotlin.time.Clock
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

@OptIn(ExperimentalUuidApi::class)
internal class AuthorizationService(
    private val store: ElevatePlatformStore,
    private val userRepository: UserRepository,
) {
    suspend fun targetForUser(user: User): PermissionTarget {
        val districtCode = EcdoeGeography.districtCodeOf(user.profile.jurisdiction)
        val cmcCode = EcdoeGeography.findCircuit(user.profile.jurisdiction.jurisdiction)?.code
        return PermissionTarget(
            userId = user.id.toString(),
            cmcCode = cmcCode,
            districtCode = districtCode,
        )
    }

    suspend fun getDirectGrants(userId: UserId): List<DirectGrant> = store.mutex.withLock {
        store.userGrants[userId]?.toList().orEmpty()
    }

    suspend fun getRoleAssignments(userId: UserId): List<RoleAssignment> = store.mutex.withLock {
        store.userRoles[userId]?.toList().orEmpty()
    }

    suspend fun getTokenVersion(userId: UserId): Int = store.mutex.withLock {
        store.tokenVersions[userId] ?: 1
    }

    suspend fun isEmailVerified(userId: UserId): Boolean = store.mutex.withLock {
        store.emailVerified[userId] ?: false
    }

    suspend fun ensureDefaultEducatorRole(userId: UserId) = store.mutex.withLock {
        val list = store.userRoles.getOrPut(userId) { mutableListOf() }
        if (list.none { it.role.key == RoleKey.Educator }) {
            list += RoleAssignment(DefaultRoles.educator, PermissionScope.Self(userId.toString()))
        }
        store.tokenVersions.putIfAbsent(userId, 1)
        store.emailVerified.putIfAbsent(userId, false)
    }

    suspend fun hasPermission(actor: UserId, grant: Grant, target: PermissionTarget): Boolean {
        val (grants, roles) = store.mutex.withLock {
            store.userGrants[actor]?.toList().orEmpty() to store.userRoles[actor]?.toList().orEmpty()
        }
        return can(actor, grant, target, grants, roles)
    }

    suspend fun requirePermission(
        actor: UserId,
        grant: Grant,
        target: PermissionTarget,
        message: String = "Missing required permission: ${grant.key}",
    ) {
        if (!hasPermission(actor, grant, target)) {
            throw UserDomainError.Forbidden(message)
        }
    }

    suspend fun canSeeSensitiveFields(actor: UserId, targetUser: User): Boolean {
        if (actor == targetUser.id) return true
        return hasPermission(actor, Grant.UserReadSensitive, targetForUser(targetUser))
    }

    /** Prevents privilege escalation: actor must already hold every grant inside the requested role & scope. */
    suspend fun assignRole(
        actor: UserId,
        targetUserId: UserId,
        request: AssignRoleRequest,
        requestId: String? = null,
    ) {
        val targetUser = userRepository.findById(targetUserId) ?: throw UserDomainError.UserNotFound(targetUserId)
        val role = DefaultRoles.byKey(request.role_key)
        val fallbackDistrict = EcdoeGeography.districtCodeOf(targetUser.profile.jurisdiction)
        val requestedScope = PermissionScope.parse(request.scope, fallbackDistrict)
        val target = targetForUser(targetUser)

        requirePermission(actor, Grant.RoleAssign, target)

        // Ensure actor holds every grant bundled in the role covering the requested scope
        val (actorGrants, actorRoles) = store.mutex.withLock {
            store.userGrants[actor]?.toList().orEmpty() to store.userRoles[actor]?.toList().orEmpty()
        }
        val coversEveryGrant = role.grants.all { g ->
            actorGrants.any { it.grant == g && it.scope.coversScope(requestedScope) } ||
                actorRoles.any { g in it.role.grants && it.scope.coversScope(requestedScope) }
        }
        if (!coversEveryGrant) {
            throw UserDomainError.PrivilegeEscalation(
                "You cannot assign role '${role.key.key}' at scope '${requestedScope.label()}' because you do not hold all of its permissions at that scope.",
            )
        }

        store.mutex.withLock {
            val list = store.userRoles.getOrPut(targetUserId) { mutableListOf() }
            if (list.none { it.role.key == role.key && it.scope == requestedScope }) {
                list += RoleAssignment(role, requestedScope)
            }
        }
        recordAudit(
            actorUserId = actor,
            action = "role.assigned",
            targetType = "user",
            targetId = targetUserId.toString(),
            reason = request.reason,
            requestId = requestId,
            detail = "role=${role.key.key}, scope=${requestedScope.label()}",
        )
    }

    /** Prevents removing the last provincial administrator. */
    suspend fun revokeRole(
        actor: UserId,
        targetUserId: UserId,
        roleKey: RoleKey,
        scopeRaw: String,
        reason: String? = null,
        requestId: String? = null,
    ) {
        val targetUser = userRepository.findById(targetUserId) ?: throw UserDomainError.UserNotFound(targetUserId)
        val target = targetForUser(targetUser)
        requirePermission(actor, Grant.RoleAssign, target)

        val requestedScope = PermissionScope.parse(scopeRaw)
        store.mutex.withLock {
            if (roleKey == RoleKey.Admin && requestedScope == PermissionScope.Province) {
                val adminCount = store.userRoles.entries.count { (_, assignments) ->
                    assignments.any { it.role.key == RoleKey.Admin && it.scope == PermissionScope.Province }
                }
                if (adminCount <= 1) {
                    throw UserDomainError.LastAdminProtected()
                }
            }
            store.userRoles[targetUserId]?.removeAll {
                it.role.key == roleKey && it.scope == requestedScope
            }
        }
        recordAudit(
            actorUserId = actor,
            action = "role.revoked",
            targetType = "user",
            targetId = targetUserId.toString(),
            reason = reason,
            requestId = requestId,
            detail = "role=${roleKey.key}, scope=${requestedScope.label()}",
        )
    }

    suspend fun assignDirectGrant(
        actor: UserId,
        targetUserId: UserId,
        request: AssignGrantRequest,
        requestId: String? = null,
    ) {
        val targetUser = userRepository.findById(targetUserId) ?: throw UserDomainError.UserNotFound(targetUserId)
        val fallbackDistrict = EcdoeGeography.districtCodeOf(targetUser.profile.jurisdiction)
        val requestedScope = PermissionScope.parse(request.scope, fallbackDistrict)
        requirePermission(actor, Grant.GrantAssign, targetForUser(targetUser))

        val (actorGrants, actorRoles) = store.mutex.withLock {
            store.userGrants[actor]?.toList().orEmpty() to store.userRoles[actor]?.toList().orEmpty()
        }
        val holdsGrant = actorGrants.any { it.grant == request.grant && it.scope.coversScope(requestedScope) } ||
            actorRoles.any { request.grant in it.role.grants && it.scope.coversScope(requestedScope) }
        if (!holdsGrant) {
            throw UserDomainError.PrivilegeEscalation()
        }

        store.mutex.withLock {
            val list = store.userGrants.getOrPut(targetUserId) { mutableListOf() }
            if (list.none { it.grant == request.grant && it.scope == requestedScope }) {
                list += DirectGrant(request.grant, requestedScope)
            }
        }
        recordAudit(
            actorUserId = actor,
            action = "grant.assigned",
            targetType = "user",
            targetId = targetUserId.toString(),
            reason = request.reason,
            requestId = requestId,
            detail = "grant=${request.grant.key}, scope=${requestedScope.label()}",
        )
    }

    suspend fun recordAudit(
        actorUserId: UserId?,
        action: String,
        targetType: String,
        targetId: String,
        reason: String? = null,
        requestId: String? = null,
        detail: String? = null,
    ) = store.mutex.withLock {
        store.auditLogs.add(
            0,
            AuditLogEntry(
                id = Uuid.generateV7().toString(),
                actorUserId = actorUserId?.toString(),
                action = action,
                targetType = targetType,
                targetId = targetId,
                reason = reason?.take(255),
                requestId = requestId?.take(64),
                detail = detail?.take(512),
                tsOccurred = Clock.System.now().epochSeconds,
            ),
        )
    }

    suspend fun listAuditLogs(actor: UserId, limit: Int = 100, actionFilter: String? = null): List<AuditLogEntry> {
        requirePermission(actor, Grant.AuditRead, PermissionTarget())
        return store.mutex.withLock {
            store.auditLogs
                .filter { actionFilter.isNullOrBlank() || it.action.contains(actionFilter, ignoreCase = true) }
                .take(limit.coerceIn(1, 500))
        }
    }
}

@OptIn(ExperimentalUuidApi::class)
internal class InviteAndSettingsService(
    private val store: ElevatePlatformStore,
    private val authz: AuthorizationService,
    private val emailSender: EmailSender,
) {
    suspend fun getSignupMode(): SignupMode = store.mutex.withLock { store.signupMode }

    suspend fun updateSignupMode(
        actor: UserId,
        mode: SignupMode,
        reason: String? = null,
        requestId: String? = null,
    ): SignupMode {
        authz.requirePermission(actor, Grant.SettingsSignupMode, PermissionTarget())
        val previous = store.mutex.withLock {
            val old = store.signupMode
            store.signupMode = mode
            old
        }
        authz.recordAudit(
            actorUserId = actor,
            action = "settings.signup_mode_changed",
            targetType = "setting",
            targetId = "signup_mode",
            reason = reason,
            requestId = requestId,
            detail = "from=${previous.name}, to=${mode.name}",
        )
        return mode
    }

    suspend fun createInvite(
        actor: UserId,
        request: CreateInviteRequest,
        requestId: String? = null,
    ): InviteSummaryDto {
        authz.requirePermission(actor, Grant.InviteCreate, PermissionTarget())
        val normalizedEmail = Email(request.email.trim()).normalized()
        val now = Clock.System.now().epochSeconds
        val ttlSeconds = request.expires_hours.coerceIn(1, 24 * 14) * 3600L
        val rawToken = TokenCrypto.generateOpaqueToken(32)
        val tokenHash = TokenCrypto.sha256Hex(rawToken)

        val delivery = emailSender.send(
            toEmail = normalizedEmail,
            subject = "Your Elevate invitation token",
            body = "You have been invited to create an Elevate account for $normalizedEmail.\n\n" +
                "Invitation token: $rawToken\n" +
                "This single-use token expires in ${request.expires_hours.coerceIn(1, 24 * 14)} hours.",
        )

        val record = StoredInviteToken(
            id = Uuid.generateV7().toString(),
            emailNormalized = normalizedEmail,
            tokenHash = tokenHash,
            emailDeliveryStatus = delivery.wireStatus,
            createdBy = actor.toString(),
            createdAt = now,
            expiresAt = now + ttlSeconds,
        )

        store.mutex.withLock {
            store.invites.add(0, record)
        }
        authz.recordAudit(
            actorUserId = actor,
            action = "invite.created",
            targetType = "invite",
            targetId = record.id,
            reason = request.reason,
            requestId = requestId,
            detail = "email=$normalizedEmail, delivery=${delivery.wireStatus}",
        )
        return record.toDto(now)
    }

    suspend fun resendInvite(
        actor: UserId,
        inviteId: String,
        requestId: String? = null,
    ): InviteSummaryDto {
        authz.requirePermission(actor, Grant.InviteCreate, PermissionTarget())
        val now = Clock.System.now().epochSeconds
        val existing = store.mutex.withLock {
            store.invites.firstOrNull { it.id == inviteId }
        } ?: throw IllegalArgumentException("Invitation not found.")

        // Revoke old token before issuing a fresh one
        revokeInviteInternal(actor, inviteId, "Reissued replacement invite", requestId, now)
        return createInvite(
            actor = actor,
            request = CreateInviteRequest(email = existing.emailNormalized, expires_hours = 72, reason = "Resend"),
            requestId = requestId,
        )
    }

    suspend fun revokeInvite(actor: UserId, inviteId: String, reason: String? = null, requestId: String? = null) {
        authz.requirePermission(actor, Grant.InviteRevoke, PermissionTarget())
        revokeInviteInternal(actor, inviteId, reason, requestId, Clock.System.now().epochSeconds)
    }

    private suspend fun revokeInviteInternal(
        actor: UserId,
        inviteId: String,
        reason: String?,
        requestId: String?,
        now: Long,
    ) {
        store.mutex.withLock {
            val idx = store.invites.indexOfFirst { it.id == inviteId }
            if (idx >= 0) {
                val current = store.invites[idx]
                if (current.usedAt == null && current.revokedAt == null) {
                    store.invites[idx] = current.copy(revokedAt = now, revokedBy = actor.toString())
                }
            }
        }
        authz.recordAudit(
            actorUserId = actor,
            action = "invite.revoked",
            targetType = "invite",
            targetId = inviteId,
            reason = reason,
            requestId = requestId,
        )
    }

    /**
     * Validates and atomically consumes a single-use invite token during signup.
     * Uses one generic error message for wrong, expired, revoked, used, or mismatched tokens.
     */
    suspend fun validateAndConsumeForSignup(email: Email, rawToken: String?, newUserId: UserId) {
        val now = Clock.System.now().epochSeconds
        val normalizedEmail = email.normalized()
        val consumedId: String? = store.mutex.withLock {
            if (store.signupMode == SignupMode.OPEN && rawToken.isNullOrBlank()) {
                return@withLock null
            }
            if (rawToken.isNullOrBlank()) {
                throw UserDomainError.InviteInvalid()
            }
            val hashed = TokenCrypto.sha256Hex(rawToken.trim())
            val idx = store.invites.indexOfFirst { TokenCrypto.constantTimeEquals(it.tokenHash, hashed) }
            if (idx < 0) throw UserDomainError.InviteInvalid()

            val record = store.invites[idx]
            val valid = record.emailNormalized == normalizedEmail &&
                record.usedAt == null &&
                record.revokedAt == null &&
                record.expiresAt > now
            if (!valid) throw UserDomainError.InviteInvalid()

            store.invites[idx] = record.copy(usedAt = now, usedByUserId = newUserId.toString())
            record.id
        }

        if (consumedId != null) {
            authz.recordAudit(
                actorUserId = newUserId,
                action = "invite.consumed",
                targetType = "invite",
                targetId = consumedId,
                detail = "email=$normalizedEmail",
            )
        }
    }

    suspend fun listInvites(actor: UserId): List<InviteSummaryDto> {
        authz.requirePermission(actor, Grant.InviteCreate, PermissionTarget())
        val now = Clock.System.now().epochSeconds
        return store.mutex.withLock {
            store.invites.map { it.toDto(now) }
        }
    }

    private fun StoredInviteToken.toDto(now: Long): InviteSummaryDto {
        val status = when {
            usedAt != null -> "used"
            revokedAt != null -> "revoked"
            expiresAt <= now -> "expired"
            else -> "pending"
        }
        return InviteSummaryDto(
            id = id,
            email = emailNormalized,
            status = status,
            email_delivery_status = emailDeliveryStatus,
            created_by = createdBy,
            created_at = createdAt,
            expires_at = expiresAt,
            used_at = usedAt,
            revoked_at = revokedAt,
        )
    }
}

@OptIn(ExperimentalUuidApi::class)
internal class AccountSecurityService(
    private val store: ElevatePlatformStore,
    private val userRepository: UserRepository,
    private val authz: AuthorizationService,
    private val emailSender: EmailSender,
) {
    suspend fun revokeSessions(actor: UserId, targetUserId: UserId, reason: String? = null) {
        if (actor != targetUserId) {
            val target = userRepository.findById(targetUserId) ?: throw UserDomainError.UserNotFound(targetUserId)
            authz.requirePermission(actor, Grant.UserStatus, authz.targetForUser(target))
        }
        val newVersion = store.mutex.withLock {
            val next = (store.tokenVersions[targetUserId] ?: 1) + 1
            store.tokenVersions[targetUserId] = next
            next
        }
        authz.recordAudit(
            actorUserId = actor,
            action = "session.revoked",
            targetType = "user",
            targetId = targetUserId.toString(),
            reason = reason,
            detail = "token_version=$newVersion",
        )
    }

    suspend fun issueEmailVerificationToken(userId: UserId, email: Email): String {
        val now = Clock.System.now().epochSeconds
        val raw = TokenCrypto.generateOpaqueToken(32)
        val hash = TokenCrypto.sha256Hex(raw)
        store.mutex.withLock {
            store.actionTokens += StoredAccountActionToken(
                id = Uuid.generateV7().toString(),
                userId = userId.toString(),
                emailNormalized = email.normalized(),
                purpose = AccountTokenPurpose.EMAIL_VERIFY,
                tokenHash = hash,
                createdAt = now,
                expiresAt = now + 24 * 3600L,
            )
        }
        val delivery = emailSender.send(
            toEmail = email.normalized(),
            subject = "Verify your Elevate email address",
            body = "Confirm your email address with this verification token:\n\n$raw\n\nExpires in 24 hours.",
        )
        return delivery.wireStatus
    }

    suspend fun confirmEmailVerification(email: Email, rawToken: String) {
        val now = Clock.System.now().epochSeconds
        val hash = TokenCrypto.sha256Hex(rawToken.trim())
        val normalized = email.normalized()
        val userId = store.mutex.withLock {
            val idx = store.actionTokens.indexOfFirst {
                it.purpose == AccountTokenPurpose.EMAIL_VERIFY &&
                    TokenCrypto.constantTimeEquals(it.tokenHash, hash) &&
                    it.emailNormalized == normalized &&
                    it.usedAt == null &&
                    it.expiresAt > now
            }
            if (idx < 0) throw UserDomainError.InviteInvalid("Verification token is invalid or expired.")
            val rec = store.actionTokens[idx]
            store.actionTokens[idx] = rec.copy(usedAt = now)
            val uid = UserId.fromString(rec.userId)
            store.emailVerified[uid] = true
            uid
        }
        authz.recordAudit(userId, "account.email_verified", "user", userId.toString())
    }

    suspend fun requestPasswordResetLink(email: Email) {
        val user = userRepository.findByEmail(email) ?: return // Do not leak account existence
        val now = Clock.System.now().epochSeconds
        val raw = TokenCrypto.generateOpaqueToken(32)
        val hash = TokenCrypto.sha256Hex(raw)
        store.mutex.withLock {
            store.actionTokens += StoredAccountActionToken(
                id = Uuid.generateV7().toString(),
                userId = user.id.toString(),
                emailNormalized = email.normalized(),
                purpose = AccountTokenPurpose.PASSWORD_RESET,
                tokenHash = hash,
                createdAt = now,
                expiresAt = now + 3600L, // 1 hour expiring reset link
            )
        }
        emailSender.send(
            toEmail = email.normalized(),
            subject = "Elevate password reset link",
            body = "Use this single-use reset token within 1 hour:\n\n$raw",
        )
        authz.recordAudit(null, "account.password_reset_requested", "user", user.id.toString())
    }

    suspend fun consumePasswordResetToken(email: Email, rawToken: String): UserId {
        val now = Clock.System.now().epochSeconds
        val hash = TokenCrypto.sha256Hex(rawToken.trim())
        val normalized = email.normalized()
        return store.mutex.withLock {
            val idx = store.actionTokens.indexOfFirst {
                it.purpose == AccountTokenPurpose.PASSWORD_RESET &&
                    TokenCrypto.constantTimeEquals(it.tokenHash, hash) &&
                    it.emailNormalized == normalized &&
                    it.usedAt == null &&
                    it.expiresAt > now
            }
            if (idx < 0) throw UserDomainError.InviteInvalid("Reset token is invalid or expired.")
            val rec = store.actionTokens[idx]
            store.actionTokens[idx] = rec.copy(usedAt = now)
            UserId.fromString(rec.userId)
        }
    }

    suspend fun queuePurgedAccount(userId: UserId) {
        val now = Clock.System.now().epochSeconds
        val retentionSeconds = 120L * 86400L // 120 days max per roadmap decision
        store.mutex.withLock {
            store.purgeQueue[userId.toString()] = StoredPurgeEntry(
                userId = userId.toString(),
                purgedAt = now,
                anonymiseAfter = now + retentionSeconds,
            )
        }
    }

    /** Anonymises award and audit records whose 120-day post-purge window has elapsed. */
    suspend fun anonymiseExpiredPurgedRecords(nowEpoch: Long = Clock.System.now().epochSeconds): Int =
        store.mutex.withLock {
            var anonymised = 0
            val expiredIds = store.purgeQueue.values
                .filter { it.anonymisedAt == null && it.anonymiseAfter <= nowEpoch }
                .map { it.userId }
            for (uid in expiredIds) {
                for (i in store.awards.indices) {
                    if (store.awards[i].userId == uid) {
                        store.awards[i] = store.awards[i].copy(userId = "anonymised", awarderUserId = null)
                    }
                }
                for (i in store.auditLogs.indices) {
                    val entry = store.auditLogs[i]
                    if (entry.targetId == uid || entry.actorUserId == uid) {
                        store.auditLogs[i] = entry.copy(
                            actorUserId = if (entry.actorUserId == uid) "anonymised" else entry.actorUserId,
                            targetId = if (entry.targetId == uid) "anonymised" else entry.targetId,
                            detail = "[anonymised per 120-day retention policy]",
                        )
                    }
                }
                store.purgeQueue[uid] = store.purgeQueue[uid]!!.copy(anonymisedAt = nowEpoch)
                anonymised++
            }
            anonymised
        }
}

@OptIn(ExperimentalUuidApi::class)
internal class LearningService(
    private val store: ElevatePlatformStore,
    private val userRepository: UserRepository,
    private val portfolioRepository: PortfolioRepository,
    private val authz: AuthorizationService,
    private val malwareScanner: MalwareScanner,
) {
    suspend fun listProgrammes(districtFilter: String? = null): List<Programme> = store.mutex.withLock {
        store.programmes.filter { districtFilter.isNullOrBlank() || it.districtCode == null || it.districtCode == districtFilter }
    }

    suspend fun createProgramme(actor: UserId, req: CreateProgrammeRequest): Programme {
        val target = PermissionTarget(districtCode = req.district_code)
        authz.requirePermission(actor, Grant.ProgrammeManage, target)
        require(req.cptd_points in 0..100) { "CPTD points must be between 0 and 100." }
        val programme = Programme(
            id = Uuid.generateV7().toString(),
            code = req.code.trim().uppercase(),
            title = req.title.trim(),
            description = req.description.trim(),
            certificateCode = req.certificate_code.trim(),
            badgeName = req.badge_name?.trim()?.ifBlank { null },
            activityType = req.activity_type,
            cptdPoints = req.cptd_points,
            durationDays = req.duration_days.coerceAtLeast(1),
            saceEndorsed = req.sace_endorsed,
            requiresEvidence = req.requires_evidence,
            districtCode = req.district_code?.trim()?.uppercase()?.ifBlank { null },
        )
        store.mutex.withLock { store.programmes += programme }
        authz.recordAudit(actor, "programme.created", "programme", programme.id, detail = programme.code)
        return programme
    }

    suspend fun listSessions(districtFilter: String? = null): List<WorkshopSession> = store.mutex.withLock {
        store.sessions.filter { districtFilter.isNullOrBlank() || it.districtCode == districtFilter }
    }

    suspend fun createSession(actor: UserId, req: CreateSessionRequest): WorkshopSession {
        authz.requirePermission(
            actor,
            Grant.SessionManage,
            PermissionTarget(cmcCode = req.cmc_code, districtCode = req.district_code),
        )
        val session = WorkshopSession(
            id = Uuid.generateV7().toString(),
            programmeId = req.programme_id,
            title = req.title.trim(),
            districtCode = req.district_code.trim().uppercase(),
            cmcCode = req.cmc_code?.trim()?.uppercase()?.ifBlank { null },
            facilitatorUserId = actor.toString(),
            startsAt = req.starts_at,
            endsAt = req.ends_at,
            checkInCode = "${req.district_code.take(3).uppercase()}${TokenCrypto.generateShortCode(5)}",
            maxParticipants = req.max_participants.coerceIn(1, 500),
        )
        store.mutex.withLock { store.sessions += session }
        authz.recordAudit(actor, "session.created", "session", session.id, detail = session.title)
        return session
    }

    suspend fun enroll(actor: UserId, sessionId: String): Enrollment {
        val now = Clock.System.now().epochSeconds
        val enrollment = store.mutex.withLock {
            val session = store.sessions.firstOrNull { it.id == sessionId }
                ?: throw IllegalArgumentException("Workshop session not found.")
            val existing = store.enrollments.firstOrNull {
                it.sessionId == sessionId && it.userId == actor.toString()
            }
            if (existing != null) return@withLock existing
            val enrolledCount = store.enrollments.count { it.sessionId == sessionId }
            if (enrolledCount >= session.maxParticipants) {
                throw IllegalArgumentException("Workshop session is full.")
            }
            Enrollment(
                id = Uuid.generateV7().toString(),
                sessionId = sessionId,
                programmeId = session.programmeId,
                userId = actor.toString(),
                status = EnrollmentStatus.Enrolled,
                createdAt = now,
            ).also { store.enrollments += it }
        }
        authz.recordAudit(actor, "enrollment.created", "enrollment", enrollment.id, detail = "session=$sessionId")
        return enrollment
    }

    suspend fun checkInAttendance(
        actor: UserId,
        sessionId: String,
        checkInCode: String,
        clientRequestId: String? = null,
    ): Pair<Enrollment, Boolean> {
        val now = Clock.System.now().epochSeconds
        val result = store.mutex.withLock {
            if (!clientRequestId.isNullOrBlank() && clientRequestId in store.idempotencyKeys) {
                val existing = store.enrollments.firstOrNull {
                    it.sessionId == sessionId && it.userId == actor.toString()
                } ?: throw IllegalArgumentException("Duplicate request recorded without enrollment.")
                return@withLock existing to true
            }
            val session = store.sessions.firstOrNull { it.id == sessionId }
                ?: throw IllegalArgumentException("Workshop session not found.")
            if (!session.checkInCode.equals(checkInCode.trim(), ignoreCase = true)) {
                throw IllegalArgumentException("Invalid attendance check-in code.")
            }
            val idx = store.enrollments.indexOfFirst {
                it.sessionId == sessionId && it.userId == actor.toString()
            }
            if (idx < 0) throw IllegalArgumentException("You must enrol before checking in.")
            val updated = store.enrollments[idx].copy(status = EnrollmentStatus.Attended, attendedAt = now)
            store.enrollments[idx] = updated
            if (!clientRequestId.isNullOrBlank()) store.idempotencyKeys += clientRequestId
            updated to false
        }
        if (!result.second) {
            authz.recordAudit(actor, "attendance.checked_in", "enrollment", result.first.id)
        }
        return result
    }

    suspend fun submitEvidence(actor: UserId, req: SubmitEvidenceRequest): Pair<EvidenceSubmission, Boolean> {
        val now = Clock.System.now().epochSeconds
        require(req.title.isNotBlank() && req.reflection.isNotBlank()) {
            "Evidence title and reflection are required."
        }
        if (req.file_size_bytes != null && req.file_size_bytes > UploadPolicy.MAX_UPLOAD_BYTES) {
            throw UserDomainError.UploadRejected("File exceeds the 10 MB maximum upload size.")
        }
        if (!req.mime_type.isNullOrBlank() && req.mime_type !in UploadPolicy.ALLOWED_MIME_TYPES) {
            throw UserDomainError.UploadRejected("Unsupported file type '${req.mime_type}'.")
        }
        if (!req.file_name.isNullOrBlank()) {
            val scan = malwareScanner.scan(req.file_name, req.mime_type ?: "", req.file_size_bytes ?: 0L)
            if (scan is ScanResult.Rejected) throw UserDomainError.UploadRejected(scan.reason)
        }

        val outcome = store.mutex.withLock {
            if (!req.client_request_id.isNullOrBlank() && req.client_request_id in store.idempotencyKeys) {
                val existing = store.evidenceSubmissions.firstOrNull {
                    it.enrollmentId == req.enrollment_id && it.userId == actor.toString()
                } ?: throw IllegalArgumentException("Duplicate evidence submission ignored.")
                return@withLock existing to true
            }
            val enrollment = store.enrollments.firstOrNull { it.id == req.enrollment_id }
                ?: throw IllegalArgumentException("Enrollment not found.")
            if (enrollment.userId != actor.toString()) {
                throw UserDomainError.Forbidden("You can only submit evidence for your own enrolment.")
            }
            val sub = EvidenceSubmission(
                id = Uuid.generateV7().toString(),
                enrollmentId = req.enrollment_id,
                userId = actor.toString(),
                title = req.title.trim(),
                reflection = req.reflection.trim(),
                fileName = req.file_name?.trim(),
                mimeType = req.mime_type?.trim(),
                fileSizeBytes = req.file_size_bytes,
                status = EvidenceStatus.Pending,
                submittedAt = now,
            )
            store.evidenceSubmissions.add(0, sub)
            if (!req.client_request_id.isNullOrBlank()) store.idempotencyKeys += req.client_request_id
            sub to false
        }
        if (!outcome.second) {
            authz.recordAudit(actor, "evidence.submitted", "evidence", outcome.first.id, detail = req.title)
        }
        return outcome
    }

    /**
     * Reviews submitted evidence. Enforces self-review prohibition and automatically
     * awards the programme's certificate (plus optional badge) when all requirements pass.
     */
    suspend fun reviewEvidence(
        reviewer: UserId,
        evidenceId: String,
        req: ReviewEvidenceRequest,
    ): Pair<EvidenceSubmission, AwardRecord?> {
        require(req.decision == EvidenceStatus.Approved || req.decision == EvidenceStatus.Rejected) {
            "Decision must be Approved or Rejected."
        }
        val existing = store.mutex.withLock {
            store.evidenceSubmissions.firstOrNull { it.id == evidenceId }
        } ?: throw IllegalArgumentException("Evidence submission not found.")

        if (existing.userId == reviewer.toString()) {
            throw UserDomainError.SelfReviewBlocked()
        }

        val recipientId = UserId.fromString(existing.userId)
        val recipient = userRepository.findById(recipientId) ?: throw UserDomainError.UserNotFound(recipientId)
        authz.requirePermission(reviewer, Grant.EvidenceReview, authz.targetForUser(recipient))

        val now = Clock.System.now().epochSeconds
        val (updatedSub, autoAward) = store.mutex.withLock {
            val idx = store.evidenceSubmissions.indexOfFirst { it.id == evidenceId }
            val updated = store.evidenceSubmissions[idx].copy(
                status = req.decision,
                reviewerUserId = reviewer.toString(),
                reviewNote = req.note?.trim(),
                reviewedAt = now,
            )
            store.evidenceSubmissions[idx] = updated

            var createdAward: AwardRecord? = null
            if (req.decision == EvidenceStatus.Approved) {
                val enrIdx = store.enrollments.indexOfFirst { it.id == updated.enrollmentId }
                if (enrIdx >= 0) {
                    val enrollment = store.enrollments[enrIdx]
                    val programme = store.programmes.firstOrNull { it.id == enrollment.programmeId }
                    if (programme != null && enrollment.status == EnrollmentStatus.Attended) {
                        val cert = ElevateCatalog.findCertificate(programme.certificateCode)
                        val activeCertCodes = store.awards
                            .filter { it.userId == existing.userId && it.kind == AwardKind.Certificate && it.status == AwardStatus.Active }
                            .map { it.code }
                            .toSet()
                        val prereqsMet = cert == null || cert.prerequisites.all { it in activeCertCodes }
                        if (prereqsMet && cert != null && cert.code !in activeCertCodes) {
                            createdAward = AwardRecord(
                                id = Uuid.generateV7().toString(),
                                userId = existing.userId,
                                kind = AwardKind.Certificate,
                                code = cert.code,
                                title = cert.name,
                                points = programme.cptdPoints,
                                activityType = programme.activityType,
                                awarderUserId = reviewer.toString(),
                                status = AwardStatus.Active,
                                issuedAt = now,
                                verificationCode = "ELV-${TokenCrypto.generateShortCode(10)}",
                                sourceEnrollmentId = enrollment.id,
                            )
                            store.awards += createdAward
                            store.enrollments[enrIdx] = enrollment.copy(status = EnrollmentStatus.Completed)

                            // Optional linked badge
                            programme.badgeName?.let { badgeName ->
                                val alreadyHas = store.awards.any {
                                    it.userId == existing.userId && it.kind == AwardKind.Badge && it.code == badgeName && it.status == AwardStatus.Active
                                }
                                if (!alreadyHas) {
                                    store.awards += AwardRecord(
                                        id = Uuid.generateV7().toString(),
                                        userId = existing.userId,
                                        kind = AwardKind.Badge,
                                        code = badgeName,
                                        title = badgeName,
                                        points = ElevateCatalog.findBadge(badgeName)?.cptdPoints ?: 0,
                                        awarderUserId = reviewer.toString(),
                                        status = AwardStatus.Active,
                                        issuedAt = now,
                                        verificationCode = "ELV-${TokenCrypto.generateShortCode(10)}",
                                        sourceEnrollmentId = enrollment.id,
                                    )
                                }
                            }
                        }
                    }
                }
            }
            updated to createdAward
        }

        if (autoAward != null) {
            val portfolio = portfolioRepository.getByUserId(recipientId)
            portfolioRepository.save(
                portfolio.copy(certificates = (portfolio.certificates + autoAward.code).distinct()),
            )
            authz.recordAudit(
                actorUserId = reviewer,
                action = "certificate.auto_awarded",
                targetType = "award",
                targetId = autoAward.id,
                detail = "recipient=${recipientId}, code=${autoAward.code}, points=${autoAward.points}",
            )
        }
        authz.recordAudit(
            actorUserId = reviewer,
            action = "evidence.reviewed",
            targetType = "evidence",
            targetId = evidenceId,
            reason = req.note,
            detail = "decision=${req.decision.name}",
        )
        return updatedSub to autoAward
    }

    suspend fun getAwardsForUser(userId: UserId): List<AwardRecord> = store.mutex.withLock {
        store.awards.filter { it.userId == userId.toString() }.sortedByDescending { it.issuedAt }
    }

    suspend fun revokeAward(actor: UserId, awardId: String, reason: String?): AwardRecord {
        val now = Clock.System.now().epochSeconds
        val award = store.mutex.withLock {
            store.awards.firstOrNull { it.id == awardId }
        } ?: throw IllegalArgumentException("Award record not found.")

        val user = userRepository.findById(UserId.fromString(award.userId))
            ?: throw UserDomainError.UserNotFound(UserId.fromString(award.userId))
        val neededGrant = if (award.kind == AwardKind.Certificate) Grant.CertificateRevoke else Grant.BadgeRevoke
        authz.requirePermission(actor, neededGrant, authz.targetForUser(user))

        val updated = store.mutex.withLock {
            val idx = store.awards.indexOfFirst { it.id == awardId }
            store.awards[idx].copy(
                status = AwardStatus.Revoked,
                revokedAt = now,
                revocationReason = reason?.trim(),
            ).also { store.awards[idx] = it }
        }
        authz.recordAudit(actor, "award.revoked", "award", awardId, reason = reason, detail = updated.code)
        return updated
    }

    suspend fun getCptdCycleSummary(userId: UserId): CptdCycleSummary {
        val now = Clock.System.now().epochSeconds
        val threeYears = 3L * 365L * 86400L
        val cycleStart = now - threeYears
        val activeAwards = store.mutex.withLock {
            store.awards.filter {
                it.userId == userId.toString() && it.status == AwardStatus.Active && it.issuedAt >= cycleStart
            }
        }
        val t1 = activeAwards.filter { it.activityType == CptdActivityType.Type1TeacherInitiated }.sumOf { it.points }
        val t2 = activeAwards.filter { it.activityType == CptdActivityType.Type2SchoolInitiated }.sumOf { it.points }
        val t3 = activeAwards.filter {
            it.activityType == null || it.activityType == CptdActivityType.Type3ExternallyInitiated
        }.sumOf { it.points }
        return CptdCycleSummary(
            userId = userId.toString(),
            cycleStartEpoch = cycleStart,
            cycleEndEpoch = now,
            totalPoints = t1 + t2 + t3,
            type1Points = t1,
            type2Points = t2,
            type3Points = t3,
        )
    }

    suspend fun listEvidenceForReviewer(reviewer: UserId): List<EvidenceSubmission> {
        authz.requirePermission(reviewer, Grant.EvidenceReview, PermissionTarget())
        return store.mutex.withLock { store.evidenceSubmissions.toList() }
    }

    /** Public minimal QR verification endpoint reflecting active vs revoked status. */
    suspend fun verifyCredential(verificationCode: String): CredentialVerificationResponse? {
        val award = store.mutex.withLock {
            store.awards.firstOrNull { it.verificationCode.equals(verificationCode.trim(), ignoreCase = true) }
        } ?: return null
        val displayName = if (award.userId == "anonymised") {
            "Anonymised Recipient"
        } else {
            runCatching { userRepository.findById(UserId.fromString(award.userId))?.fullName }.getOrNull()
                ?: "ECDOE Educator"
        }
        return CredentialVerificationResponse(
            verificationCode = award.verificationCode,
            status = award.status,
            kind = award.kind,
            code = award.code,
            title = award.title,
            recipientDisplayName = displayName,
            issuedAt = award.issuedAt,
            revokedAt = award.revokedAt,
        )
    }

    suspend fun processOfflineBatch(actor: UserId, items: List<OfflineSyncItem>): List<OfflineSyncResultItem> {
        return items.map { item ->
            runCatching {
                when (item.kind.lowercase()) {
                    "checkin" -> {
                        val sid = requireNotNull(item.session_id) { "Missing session_id" }
                        val code = requireNotNull(item.check_in_code) { "Missing check_in_code" }
                        val (_, dup) = checkInAttendance(actor, sid, code, item.client_request_id)
                        OfflineSyncResultItem(
                            client_request_id = item.client_request_id,
                            status = if (dup) "duplicate_ignored" else "applied",
                            message = if (dup) "Already checked in (duplicate ignored)." else "Attendance synced.",
                        )
                    }
                    "evidence" -> {
                        val eid = requireNotNull(item.enrollment_id) { "Missing enrollment_id" }
                        val (_, dup) = submitEvidence(
                            actor,
                            SubmitEvidenceRequest(
                                enrollment_id = eid,
                                title = requireNotNull(item.title) { "Missing title" },
                                reflection = requireNotNull(item.reflection) { "Missing reflection" },
                                client_request_id = item.client_request_id,
                            ),
                        )
                        OfflineSyncResultItem(
                            client_request_id = item.client_request_id,
                            status = if (dup) "duplicate_ignored" else "applied",
                            message = if (dup) "Already submitted (duplicate ignored)." else "Evidence synced.",
                        )
                    }
                    else -> OfflineSyncResultItem(item.client_request_id, "rejected", "Unknown offline item kind: ${item.kind}")
                }
            }.getOrElse { err ->
                OfflineSyncResultItem(item.client_request_id, "rejected", err.message ?: "Sync rejected")
            }
        }
    }
}

internal class ReportingService(
    private val store: ElevatePlatformStore,
    private val userRepository: UserRepository,
    private val authz: AuthorizationService,
    private val learningService: LearningService,
) {
    suspend fun buildComplianceReport(
        actor: UserId,
        districtCodeFilter: String? = null,
    ): DistrictComplianceReport {
        val target = PermissionTarget(districtCode = districtCodeFilter)
        val hasProvinceReport = authz.hasPermission(actor, Grant.ReportRead, PermissionTarget())
        if (!hasProvinceReport && districtCodeFilter == null) {
            throw UserDomainError.Forbidden("You must specify a district within your authorised scope.")
        }
        if (districtCodeFilter != null) {
            authz.requirePermission(actor, Grant.ReportRead, target)
        } else {
            authz.requirePermission(actor, Grant.ReportRead, PermissionTarget())
        }

        val allUsers = userRepository.findDirectory(pageSize = 1000, page = 0).items
        val scopedUsers = allUsers.filter { user ->
            val userDistrict = EcdoeGeography.districtCodeOf(user.profile.jurisdiction)
            districtCodeFilter == null || userDistrict.equals(districtCodeFilter, ignoreCase = true)
        }

        val now = Clock.System.now().epochSeconds
        val activeAwardsByUser = store.mutex.withLock {
            store.awards.filter { it.status == AwardStatus.Active }.groupBy { it.userId }
        }
        val pendingEvidenceUserIds = store.mutex.withLock {
            store.evidenceSubmissions.filter { it.status == EvidenceStatus.Pending }.map { it.userId }.toSet()
        }

        val avgPoints = if (scopedUsers.isEmpty()) 0.0 else {
            scopedUsers.map { u ->
                activeAwardsByUser[u.id.toString()].orEmpty().sumOf { it.points }
            }.average().let { (it * 10.0).roundToInt() / 10.0 }
        }

        val circuitRows = scopedUsers.groupBy {
            val d = EcdoeGeography.districtCodeOf(it.profile.jurisdiction) ?: "UNSPECIFIED"
            d to it.profile.jurisdiction.jurisdiction
        }.map { (key, members) ->
            CircuitCoverageRow(
                districtCode = key.first,
                cmcLabel = key.second,
                totalEducators = members.size,
                averageCptdPoints = members.map { m ->
                    activeAwardsByUser[m.id.toString()].orEmpty().sumOf { it.points }
                }.average().let { (it * 10.0).roundToInt() / 10.0 },
                moderationCertifiedCount = members.count { m ->
                    activeAwardsByUser[m.id.toString()].orEmpty().any { it.code == "EC-CUR-201" }
                },
                pendingEvidenceCount = members.count { it.id.toString() in pendingEvidenceUserIds },
            )
        }.sortedBy { it.districtCode }

        val certRows = ElevateCatalog.certificates.map { cert ->
            val count = scopedUsers.count { u ->
                activeAwardsByUser[u.id.toString()].orEmpty().any { it.code == cert.code }
            }
            val pct = if (scopedUsers.isEmpty()) 0.0 else ((count * 1000.0) / scopedUsers.size).roundToInt() / 10.0
            CertificateCoverageRow(cert.code, cert.name, count, pct)
        }

        return DistrictComplianceReport(
            scopeLabel = districtCodeFilter?.uppercase() ?: "PROVINCE",
            generatedAt = now,
            totalAccounts = scopedUsers.size,
            activeAccounts = scopedUsers.count { it.status == UserStatus.Active },
            verifiedSaceCount = scopedUsers.count { it.profile.saceVerification == VerificationStatus.Verified },
            verifiedPersalCount = scopedUsers.count { it.profile.persalVerification == VerificationStatus.Verified },
            pendingEvidenceCount = scopedUsers.count { it.id.toString() in pendingEvidenceUserIds },
            averageCptdPoints = avgPoints,
            circuitCoverage = circuitRows,
            certificateCoverage = certRows,
            equityByDesignation = scopedUsers.groupBy { it.profile.designation.value }
                .map { ReportingPrivacy.suppress(it.key, it.value.size) },
            equityByGender = scopedUsers.groupBy { it.profile.gender.name }
                .map { ReportingPrivacy.suppress(it.key, it.value.size) },
            equityByEthnicity = scopedUsers.groupBy { it.profile.ethnicity.name }
                .map { ReportingPrivacy.suppress(it.key, it.value.size) },
            equityByDisability = listOf(
                ReportingPrivacy.suppress("Declared disability", scopedUsers.count { it.profile.isDisabled }),
                ReportingPrivacy.suppress("No disability declared", scopedUsers.count { !it.profile.isDisabled }),
            ),
        )
    }

    suspend fun exportCsv(actor: UserId, districtCodeFilter: String?): String {
        authz.requirePermission(actor, Grant.ReportExport, PermissionTarget(districtCode = districtCodeFilter))
        val report = buildComplianceReport(actor, districtCodeFilter)
        authz.recordAudit(actor, "report.exported_csv", "report", report.scopeLabel)
        return buildString {
            appendLine("# Elevate District Compliance Report (${report.scopeLabel})")
            appendLine("# ${report.disclaimer}")
            appendLine("district_code,jurisdiction,total_educators,avg_cptd_points,moderation_certified,pending_evidence")
            for (row in report.circuitCoverage) {
                appendLine("${row.districtCode},\"${row.cmcLabel.replace("\"", "\"\"")}\",${row.totalEducators},${row.averageCptdPoints},${row.moderationCertifiedCount},${row.pendingEvidenceCount}")
            }
            appendLine()
            appendLine("certificate_code,title,active_awards,coverage_percent")
            for (cert in report.certificateCoverage) {
                appendLine("${cert.code},\"${cert.title.replace("\"", "\"\"")}\",${cert.activeAwards},${cert.coveragePercent}")
            }
        }
    }

    /** Generates a compact, standards-compliant single-page PDF summary without external dependencies. */
    suspend fun exportCompactPdf(actor: UserId, districtCodeFilter: String?): ByteArray {
        authz.requirePermission(actor, Grant.ReportExport, PermissionTarget(districtCode = districtCodeFilter))
        val report = buildComplianceReport(actor, districtCodeFilter)
        authz.recordAudit(actor, "report.exported_pdf", "report", report.scopeLabel)
        val lines = buildList {
            add("Elevate Compliance Report - Scope: ${report.scopeLabel}")
            add("Accounts: ${report.activeAccounts}/${report.totalAccounts} active | Avg CPTD (indicative): ${report.averageCptdPoints}/${report.cptdTargetPoints}")
            add("Verified SACE: ${report.verifiedSaceCount} | Verified PERSAL: ${report.verifiedPersalCount} | Pending evidence: ${report.pendingEvidenceCount}")
            add("---------------------------------------------------------------")
            report.circuitCoverage.take(12).forEach {
                add("${it.districtCode} ${it.cmcLabel}: ${it.totalEducators} staff, ${it.averageCptdPoints} pts, ${it.moderationCertifiedCount} moderated")
            }
            add("---------------------------------------------------------------")
            add("Note: Counts <5 suppressed. SACE holds the official CPTD record.")
        }
        return renderSimplePdf(lines)
    }

    private fun renderSimplePdf(lines: List<String>): ByteArray {
        fun esc(s: String) = s.replace("\\", "\\\\").replace("(", "\\(").replace(")", "\\)")
        val content = buildString {
            appendLine("BT")
            appendLine("/F1 10 Tf")
            appendLine("40 760 Td")
            appendLine("14 TL")
            lines.forEachIndexed { idx, line ->
                if (idx == 0) appendLine("(${esc(line)}) Tj")
                else appendLine("T* (${esc(line)}) Tj")
            }
            appendLine("ET")
        }
        val objs = listOf(
            "1 0 obj << /Type /Catalog /Pages 2 0 R >> endobj\n",
            "2 0 obj << /Type /Pages /Kids [3 0 R] /Count 1 >> endobj\n",
            "3 0 obj << /Type /Page /Parent 2 0 R /MediaBox [0 0 612 792] /Contents 4 0 R /Resources << /Font << /F1 5 0 R >> >> >> endobj\n",
            "4 0 obj << /Length ${content.toByteArray(Charsets.ISO_8859_1).size} >> stream\n$content\nendstream endobj\n",
            "5 0 obj << /Type /Font /Subtype /Type1 /BaseFont /Helvetica >> endobj\n",
        )
        val out = StringBuilder("%PDF-1.4\n")
        val offsets = mutableListOf(0)
        for (o in objs) {
            offsets += out.length
            out.append(o)
        }
        val xrefPos = out.length
        out.append("xref\n0 ${objs.size + 1}\n0000000000 65535 f \n")
        for (i in 1 until offsets.size) {
            out.append("%010d 00000 n \n".format(offsets[i]))
        }
        out.append("trailer << /Size ${objs.size + 1} /Root 1 0 R >>\nstartxref\n$xrefPos\n%%EOF\n")
        return out.toString().toByteArray(Charsets.ISO_8859_1)
    }
}
