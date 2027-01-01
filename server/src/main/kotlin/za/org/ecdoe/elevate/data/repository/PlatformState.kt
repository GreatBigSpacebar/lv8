package za.org.ecdoe.elevate.data.repository

import kotlinx.coroutines.sync.Mutex
import za.org.ecdoe.elevate.ElevateCatalog
import za.org.ecdoe.elevate.auth.AuditLogEntry
import za.org.ecdoe.elevate.auth.DefaultRoles
import za.org.ecdoe.elevate.auth.DirectGrant
import za.org.ecdoe.elevate.auth.PermissionScope
import za.org.ecdoe.elevate.auth.RoleAssignment
import za.org.ecdoe.elevate.auth.RoleKey
import za.org.ecdoe.elevate.auth.SignupMode
import za.org.ecdoe.elevate.learning.AwardKind
import za.org.ecdoe.elevate.learning.AwardRecord
import za.org.ecdoe.elevate.learning.AwardStatus
import za.org.ecdoe.elevate.learning.CptdActivityType
import za.org.ecdoe.elevate.learning.Enrollment
import za.org.ecdoe.elevate.learning.EnrollmentStatus
import za.org.ecdoe.elevate.learning.EvidenceStatus
import za.org.ecdoe.elevate.learning.EvidenceSubmission
import za.org.ecdoe.elevate.learning.Programme
import za.org.ecdoe.elevate.learning.WorkshopSession
import za.org.ecdoe.elevate.security.TokenCrypto
import za.org.ecdoe.elevate.value.UserId
import kotlin.time.Clock
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

internal data class StoredInviteToken(
    val id: String,
    val emailNormalized: String,
    val tokenHash: String,
    val emailDeliveryStatus: String,
    val createdBy: String,
    val createdAt: Long,
    val expiresAt: Long,
    val usedAt: Long? = null,
    val usedByUserId: String? = null,
    val revokedAt: Long? = null,
    val revokedBy: String? = null,
)

internal enum class AccountTokenPurpose {
    EMAIL_VERIFY,
    PASSWORD_RESET,
}

internal data class StoredAccountActionToken(
    val id: String,
    val userId: String,
    val emailNormalized: String,
    val purpose: AccountTokenPurpose,
    val tokenHash: String,
    val createdAt: Long,
    val expiresAt: Long,
    val usedAt: Long? = null,
)

internal data class StoredPurgeEntry(
    val userId: String,
    val purgedAt: Long,
    val anonymiseAfter: Long,
    val anonymisedAt: Long? = null,
)

/**
 * Shared thread-safe state store backing RBAC, audit logs, invitations, settings,
 * learning/evidence loop, CPTD awards, offline idempotency, and purge retention.
 */
@OptIn(ExperimentalUuidApi::class)
internal class ElevatePlatformStore(
    defaultSignupMode: SignupMode = runCatching {
        SignupMode.valueOf(System.getenv("ELEVATE_SIGNUP_MODE_DEFAULT") ?: "TOKEN_ONLY")
    }.getOrDefault(SignupMode.TOKEN_ONLY),
) {
    val mutex = Mutex()

    var signupMode: SignupMode = defaultSignupMode
    val userRoles = mutableMapOf<UserId, MutableList<RoleAssignment>>()
    val userGrants = mutableMapOf<UserId, MutableList<DirectGrant>>()
    val auditLogs = mutableListOf<AuditLogEntry>()
    val invites = mutableListOf<StoredInviteToken>()
    val actionTokens = mutableListOf<StoredAccountActionToken>()
    val tokenVersions = mutableMapOf<UserId, Int>()
    val emailVerified = mutableMapOf<UserId, Boolean>()

    val awards = mutableListOf<AwardRecord>()
    val programmes = mutableListOf<Programme>()
    val sessions = mutableListOf<WorkshopSession>()
    val enrollments = mutableListOf<Enrollment>()
    val evidenceSubmissions = mutableListOf<EvidenceSubmission>()
    val idempotencyKeys = mutableSetOf<String>()
    val purgeQueue = mutableMapOf<String, StoredPurgeEntry>()

    init {
        seedCatalogProgrammes()
    }

    private fun seedCatalogProgrammes() {
        programmes += listOf(
            Programme(
                id = Uuid.generateV7().toString(),
                code = "PRG-FND-101",
                title = "Public Service Orientation & Ethics",
                description = "Foundational ECDOE governance, public administration, and learner safeguarding induction.",
                certificateCode = "EC-FND-101",
                badgeName = "Data Stewardship",
                activityType = CptdActivityType.Type3ExternallyInitiated,
                cptdPoints = 15,
                durationDays = 1,
                saceEndorsed = false,
                requiresEvidence = true,
                districtCode = null,
            ),
            Programme(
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
            ),
            Programme(
                id = Uuid.generateV7().toString(),
                code = "PRG-LED-202",
                title = "Circuit Instructional Leadership",
                description = "Six-day SACE-endorsed leadership pathway for instructional coaching and SIP oversight.",
                certificateCode = "EC-LED-202",
                badgeName = "District Mentor",
                activityType = CptdActivityType.Type3ExternallyInitiated,
                cptdPoints = 45,
                durationDays = 6,
                saceEndorsed = true,
                requiresEvidence = true,
                districtCode = null,
            ),
        )
    }

    fun seedDemoRelationships(demoUsers: Map<String, UserId>) {
        val now = Clock.System.now().epochSeconds
        val day = 86400L

        demoUsers["sdlamini"]?.let { siphoId ->
            userRoles.getOrPut(siphoId) { mutableListOf() } +=
                RoleAssignment(DefaultRoles.admin, PermissionScope.Province)
            emailVerified[siphoId] = true
            tokenVersions[siphoId] = 1
            seedAward(siphoId, "EC-FND-101", siphoId, now - day * 150)
            seedAward(siphoId, "EC-DIG-102", siphoId, now - day * 110)
            seedAward(siphoId, "EC-CUR-201", siphoId, now - day * 60)
            seedAward(siphoId, "EC-LED-202", siphoId, now - day * 3)
        }
        demoUsers["nmokoena"]?.let { nandiId ->
            userRoles.getOrPut(nandiId) { mutableListOf() } +=
                RoleAssignment(DefaultRoles.districtOfficial, PermissionScope.District("BCM"))
            emailVerified[nandiId] = true
            tokenVersions[nandiId] = 1
            seedAward(nandiId, "EC-FND-101", demoUsers["sdlamini"], now - day * 120)
            seedAward(nandiId, "EC-DIG-102", demoUsers["sdlamini"], now - day * 90)
            seedAward(nandiId, "EC-CUR-201", demoUsers["sdlamini"], now - day * 40)
        }
        demoUsers["tndlovu"]?.let { thaboId ->
            userRoles.getOrPut(thaboId) { mutableListOf() } +=
                RoleAssignment(DefaultRoles.facilitator, PermissionScope.Circuit("ANE-MBZ", "ANE"))
            emailVerified[thaboId] = false
            tokenVersions[thaboId] = 1
            seedAward(thaboId, "EC-FND-101", demoUsers["sdlamini"], now - day * 80)
            seedAward(thaboId, "EC-INC-203", demoUsers["sdlamini"], now - day * 30)
        }
        demoUsers["pnaidoo"]?.let { priyaId ->
            userRoles.getOrPut(priyaId) { mutableListOf() } +=
                RoleAssignment(DefaultRoles.educator, PermissionScope.Self(priyaId.toString()))
            emailVerified[priyaId] = true
            tokenVersions[priyaId] = 1
            seedAward(priyaId, "EC-FND-101", demoUsers["sdlamini"], now - day * 100)
        }
        demoUsers["padams"]?.let { pieterId ->
            userRoles.getOrPut(pieterId) { mutableListOf() } +=
                RoleAssignment(DefaultRoles.educator, PermissionScope.Self(pieterId.toString()))
            emailVerified[pieterId] = true
            tokenVersions[pieterId] = 1
            seedAward(pieterId, "EC-FND-101", demoUsers["sdlamini"], now - day * 300)
        }

        val modProgramme = programmes.firstOrNull { it.code == "PRG-CUR-201" }
        val facilitatorId = demoUsers["nmokoena"] ?: demoUsers.values.firstOrNull()
        if (modProgramme != null && facilitatorId != null) {
            val session = WorkshopSession(
                id = Uuid.generateV7().toString(),
                programmeId = modProgramme.id,
                title = "BCM Term 1 CAPS Moderation Clinic",
                districtCode = "BCM",
                cmcCode = "BCM-ELC",
                facilitatorUserId = facilitatorId.toString(),
                startsAt = now + day * 2,
                endsAt = now + day * 5,
                checkInCode = "BCM${TokenCrypto.generateShortCode(5)}",
                maxParticipants = 50,
            )
            sessions += session

            demoUsers["tndlovu"]?.let { thaboId ->
                val enr = Enrollment(
                    id = Uuid.generateV7().toString(),
                    sessionId = session.id,
                    programmeId = modProgramme.id,
                    userId = thaboId.toString(),
                    status = EnrollmentStatus.Attended,
                    attendedAt = now - day,
                    createdAt = now - day * 5,
                )
                enrollments += enr
                evidenceSubmissions += EvidenceSubmission(
                    id = Uuid.generateV7().toString(),
                    enrollmentId = enr.id,
                    userId = thaboId.toString(),
                    title = "Grade 10 Mathematics SBA Moderation Reflection",
                    reflection = "Calibrated 12 scripts using provincial rubrics; removed all learner names.",
                    fileName = "moderation_reflection.pdf",
                    mimeType = "application/pdf",
                    fileSizeBytes = 148_200L,
                    status = EvidenceStatus.Pending,
                    submittedAt = now - 3600L * 4,
                )
            }
        }
    }

    private fun seedAward(userId: UserId, certCode: String, awarder: UserId?, issuedAt: Long) {
        val cert = ElevateCatalog.findCertificate(certCode) ?: return
        awards += AwardRecord(
            id = Uuid.generateV7().toString(),
            userId = userId.toString(),
            kind = AwardKind.Certificate,
            code = cert.code,
            title = cert.name,
            points = cert.cptdPoints,
            activityType = cert.activityType,
            awarderUserId = awarder?.toString(),
            status = AwardStatus.Active,
            issuedAt = issuedAt,
            verificationCode = "ELV-${TokenCrypto.generateShortCode(10)}",
        )
    }
}
