package za.org.ecdoe.elevate.auth

import kotlinx.serialization.Serializable
import za.org.ecdoe.elevate.value.UserId

/** Signup mode enforced on the server; new installations default to TOKEN_ONLY. */
@Serializable
enum class SignupMode {
    OPEN,
    TOKEN_ONLY,
}

/**
 * Granular permission grants named `resource.action`.
 * Checked on every server request — never trusted from JWT claims alone.
 */
@Serializable
enum class Grant(val key: String, val description: String) {
    UserRead("user.read", "View user profiles and directory within scope"),
    UserReadSensitive("user.read_sensitive", "View DOB, ethnicity, disability status, and PERSAL number"),
    UserWrite("user.write", "Edit user profile fields within scope"),
    UserStatus("user.status", "Transition account status within scope"),
    UserArchive("user.archive", "Archive accounts within scope"),
    UserPurge("user.purge", "Permanently purge or anonymise archived accounts"),
    RoleAssign("role.assign", "Assign or revoke roles within held scope and grants"),
    GrantAssign("grant.assign", "Assign or revoke direct grants within held scope"),
    CertificateAward("certificate.award", "Award certificates within scope"),
    CertificateRevoke("certificate.revoke", "Revoke certificates within scope"),
    BadgeAward("badge.award", "Award badges within scope"),
    BadgeRevoke("badge.revoke", "Revoke badges within scope"),
    InviteCreate("invite.create", "Create and send email signup invitation tokens"),
    InviteRevoke("invite.revoke", "Revoke pending invitation tokens"),
    SettingsSignupMode("settings.signup_mode", "Switch installation signup mode between OPEN and TOKEN_ONLY"),
    ProgrammeManage("programme.manage", "Create and manage PD programmes"),
    SessionManage("session.manage", "Create workshop sessions and attendance check-in codes"),
    EvidenceReview("evidence.review", "Review and approve/reject submitted PD evidence"),
    ReportRead("report.read", "View scoped CPTD and compliance dashboards"),
    ReportExport("report.export", "Export CSV/PDF district reports"),
    AuditRead("audit.read", "Inspect immutable audit log entries"),
    VerificationReview("verification.review", "Verify or reject SACE and PERSAL identifiers");

    companion object {
        fun fromKey(key: String): Grant? = entries.firstOrNull { it.key == key }
    }
}

/** Built-in seeded role keys. Designation remains HR metadata only. */
@Serializable
enum class RoleKey(val key: String, val label: String) {
    Educator("educator", "Educator"),
    Facilitator("facilitator", "Facilitator / Moderator"),
    DistrictOfficial("district_official", "Circuit / District Official"),
    Admin("admin", "Head Office Administrator");

    companion object {
        fun fromKey(key: String): RoleKey? = entries.firstOrNull { it.key == key }
    }
}

/**
 * Scope covering self, a single CMC circuit, a district, or the whole province.
 */
@Serializable
sealed class PermissionScope {
    @Serializable
    data class Self(val userId: String) : PermissionScope()

    @Serializable
    data class Circuit(val cmcCode: String, val districtCode: String? = null) : PermissionScope()

    @Serializable
    data class District(val districtCode: String) : PermissionScope()

    @Serializable
    data object Province : PermissionScope()

    fun covers(target: PermissionTarget): Boolean = when (this) {
        Province -> true
        is District -> target.districtCode != null && target.districtCode.equals(districtCode, ignoreCase = true)
        is Circuit -> target.cmcCode != null && target.cmcCode.equals(cmcCode, ignoreCase = true)
        is Self -> target.userId != null && target.userId == userId
    }

    fun coversScope(requested: PermissionScope): Boolean = when (this) {
        Province -> true
        is District -> when (requested) {
            Province -> false
            is District -> requested.districtCode.equals(districtCode, ignoreCase = true)
            is Circuit -> requested.districtCode?.equals(districtCode, ignoreCase = true) == true
            is Self -> false
        }
        is Circuit -> requested is Circuit && requested.cmcCode.equals(cmcCode, ignoreCase = true)
        is Self -> requested is Self && requested.userId == userId
    }

    fun label(): String = when (this) {
        Province -> "province"
        is District -> "district:$districtCode"
        is Circuit -> "circuit:$cmcCode"
        is Self -> "self:$userId"
    }

    companion object {
        fun parse(raw: String, fallbackDistrict: String? = null): PermissionScope {
            val trimmed = raw.trim()
            return when {
                trimmed.equals("province", ignoreCase = true) -> Province
                trimmed.startsWith("district:", ignoreCase = true) ->
                    District(trimmed.substringAfter(':').trim().uppercase())
                trimmed.startsWith("circuit:", ignoreCase = true) ->
                    Circuit(trimmed.substringAfter(':').trim().uppercase(), fallbackDistrict)
                trimmed.startsWith("self:", ignoreCase = true) ->
                    Self(trimmed.substringAfter(':').trim())
                else -> error("Invalid permission scope: $raw")
            }
        }
    }
}

@Serializable
data class PermissionTarget(
    val userId: String? = null,
    val cmcCode: String? = null,
    val districtCode: String? = null,
)

@Serializable
data class DirectGrant(
    val grant: Grant,
    val scope: PermissionScope,
)

@Serializable
data class RoleDefinition(
    val key: RoleKey,
    val label: String,
    val grants: Set<Grant>,
)

@Serializable
data class RoleAssignment(
    val role: RoleDefinition,
    val scope: PermissionScope,
)

/**
 * Pure authorization decision matching the roadmap specification:
 * direct grants first, then role assignments, otherwise deny.
 */
fun can(
    actor: UserId,
    grant: Grant,
    target: PermissionTarget,
    directGrants: List<DirectGrant>,
    roleAssignments: List<RoleAssignment>,
): Boolean {
    if (actor.toString().isBlank()) return false
    return directGrants.any { it.grant == grant && it.scope.covers(target) } ||
        roleAssignments.any { grant in it.role.grants && it.scope.covers(target) }
}

/** Default grants bundled with the four seeded ECDOE roles. */
object DefaultRoles {
    val educator = RoleDefinition(
        key = RoleKey.Educator,
        label = RoleKey.Educator.label,
        grants = setOf(
            Grant.UserRead,
            Grant.UserReadSensitive,
            Grant.UserWrite,
        ),
    )

    val facilitator = RoleDefinition(
        key = RoleKey.Facilitator,
        label = RoleKey.Facilitator.label,
        grants = setOf(
            Grant.UserRead,
            Grant.SessionManage,
            Grant.EvidenceReview,
            Grant.CertificateAward,
            Grant.BadgeAward,
            Grant.ReportRead,
        ),
    )

    val districtOfficial = RoleDefinition(
        key = RoleKey.DistrictOfficial,
        label = RoleKey.DistrictOfficial.label,
        grants = setOf(
            Grant.UserRead,
            Grant.UserReadSensitive,
            Grant.UserWrite,
            Grant.UserStatus,
            Grant.UserArchive,
            Grant.RoleAssign,
            Grant.InviteCreate,
            Grant.InviteRevoke,
            Grant.ProgrammeManage,
            Grant.SessionManage,
            Grant.EvidenceReview,
            Grant.CertificateAward,
            Grant.CertificateRevoke,
            Grant.BadgeAward,
            Grant.BadgeRevoke,
            Grant.VerificationReview,
            Grant.ReportRead,
            Grant.ReportExport,
            Grant.AuditRead,
        ),
    )

    val admin = RoleDefinition(
        key = RoleKey.Admin,
        label = RoleKey.Admin.label,
        grants = Grant.entries.toSet(),
    )

    val all: List<RoleDefinition> = listOf(educator, facilitator, districtOfficial, admin)

    fun byKey(key: RoleKey): RoleDefinition = all.first { it.key == key }
}

/** Immutable audit trail record. Never stores raw tokens or passwords. */
@Serializable
data class AuditLogEntry(
    val id: String,
    val actorUserId: String?,
    val action: String,
    val targetType: String,
    val targetId: String,
    val reason: String? = null,
    val requestId: String? = null,
    val detail: String? = null,
    val tsOccurred: Long,
)
