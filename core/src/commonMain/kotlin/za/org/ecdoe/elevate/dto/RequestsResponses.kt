@file:Suppress("PropertyName")

package za.org.ecdoe.elevate.dto

import kotlinx.serialization.Serializable
import za.org.ecdoe.elevate.Designation
import za.org.ecdoe.elevate.Portfolio
import za.org.ecdoe.elevate.UserStatus
import za.org.ecdoe.elevate.VerificationStatus
import za.org.ecdoe.elevate.aggregate.UserAggregate
import za.org.ecdoe.elevate.auth.DirectGrant
import za.org.ecdoe.elevate.auth.Grant
import za.org.ecdoe.elevate.auth.RoleAssignment
import za.org.ecdoe.elevate.auth.RoleKey
import za.org.ecdoe.elevate.auth.SignupMode
import za.org.ecdoe.elevate.learning.AwardRecord
import za.org.ecdoe.elevate.learning.CptdActivityType
import za.org.ecdoe.elevate.learning.CptdCycleSummary
import za.org.ecdoe.elevate.learning.EvidenceStatus
import za.org.ecdoe.elevate.serialization.Codec
import za.org.ecdoe.elevate.value.Contact
import za.org.ecdoe.elevate.value.Email
import za.org.ecdoe.elevate.value.Ethnicity
import za.org.ecdoe.elevate.value.Gender
import za.org.ecdoe.elevate.value.Jurisdiction
import za.org.ecdoe.elevate.value.UserId

@Serializable
data class LoginRequest(
    val username: String,
    val password: String,
)

@Serializable
data class AuthResponse(
    val token: String,
    val username: String,
    val userId: String? = null,
    val status: UserStatus = UserStatus.Active,
    val isRecoveryMode: Boolean = false,
    val updatePasswordRequired: Boolean = false,
    val emailVerified: Boolean = false,
    val roles: List<String> = emptyList(),
    val grants: List<String> = emptyList(),
)

@Serializable
data class SignupRequest(
    val email: String = "example@domain.org",
    val username: String = "someone",
    val password: String = "something",
    val first_name: String? = null,
    val family_name: String? = null,
    val designation: Designation? = null,
    val jurisdiction: Jurisdiction? = null,
    val school_emis: String? = null,
    val invite_token: String? = null,
) {
    companion object {
        fun toJson(request: SignupRequest) = Codec.jsonCodec.encodeToString(request)
        fun fromJson(json: String): SignupRequest = Codec.jsonCodec.decodeFromString(json)
    }
}

@Serializable
data class ForgotPasswordRequest(
    val identifier: String,
    val new_password: String,
)

@Serializable
data class PasswordResetRequestDto(
    val email: String,
)

@Serializable
data class PasswordResetConfirmDto(
    val email: String,
    val token: String,
    val new_password: String,
)

@Serializable
data class EmailVerificationConfirmDto(
    val email: String,
    val token: String,
)

@Serializable
data class ChangePasswordRequest(
    val current_password: String,
    val new_password: String,
)

@Serializable
data class UpdatePasswordRequest(
    val id: UserId,
    val password: String,
)

@Serializable
data class UpdateCredentialsRequest(
    val username: String,
    val email: String,
    val update_password: Boolean? = null,
)

@Serializable
data class UpdateStatusRequest(
    val status: UserStatus,
    val reason: String? = null,
)

@Serializable
data class UpdateVerificationRequest(
    val field: String, // "sace" or "persal"
    val status: VerificationStatus,
    val reason: String? = null,
)

@Serializable
data class ArchiveUsersRequest(
    val ids: Set<UserId>,
    val reason: String? = null,
)

@Serializable
data class PurgeArchivedRequest(
    val before_epoch_seconds: Long,
    val reason: String? = null,
)

@Serializable
data class PortfolioActionRequest(
    val value: String, // certificate code or badge name
    val reason: String? = null,
)

@Serializable
data class UpdateProfileRequest(
    val id: UserId,
    val first_names: List<String>?,
    val family_name: String?,
    val date_of_birth: Long?,
    val ethnicity: Ethnicity?,
    val gender: Gender?,
    val is_disabled: Boolean?,
    val designation: Designation?,
    val sace_number: String?,
    val persal_number: String?,
    val jurisdiction: Jurisdiction?,
    val contact_numbers: List<Contact>?,
    val contact_emails: List<Email>?,
    val school_emis: String? = null,
) {
    companion object {
        fun toJson(request: UpdateProfileRequest) = Codec.jsonCodec.encodeToString(request)
        fun fromJson(json: String): UpdateProfileRequest = Codec.jsonCodec.decodeFromString(json)
    }
}

@Serializable
data class UserDirectoryPageResponse(
    val items: List<UserAggregate>,
    val total: Int,
    val page: Int,
    val page_size: Int,
)

@Serializable
data class UserDetailResponse(
    val user: UserAggregate,
    val portfolio: Portfolio,
    val awards: List<AwardRecord> = emptyList(),
    val cptd_summary: CptdCycleSummary? = null,
    val roles: List<RoleAssignment> = emptyList(),
    val direct_grants: List<DirectGrant> = emptyList(),
    val ts_created: Long? = null,
    val ts_updated: Long? = null,
    val update_password: Boolean = false,
    val email_verified: Boolean = false,
)

@Serializable
data class BulkOperationResponse(
    val affected: Int,
    val message: String,
)

@Serializable
data class ApiErrorResponse(
    val code: String,
    val message: String,
    val request_id: String? = null,
)

@Serializable
data class MessageResponse(
    val message: String,
)

@Serializable
data class SignupSettingsResponse(
    val signup_mode: SignupMode,
)

@Serializable
data class UpdateSignupModeRequest(
    val signup_mode: SignupMode,
    val reason: String? = null,
)

@Serializable
data class CreateInviteRequest(
    val email: String,
    val expires_hours: Int = 72,
    val reason: String? = null,
)

@Serializable
data class InviteSummaryDto(
    val id: String,
    val email: String,
    val status: String, // "pending", "used", "revoked", "expired"
    val email_delivery_status: String, // "sent", "failed", "outbox_dev"
    val created_by: String,
    val created_at: Long,
    val expires_at: Long,
    val used_at: Long? = null,
    val revoked_at: Long? = null,
)

@Serializable
data class AssignRoleRequest(
    val role_key: RoleKey,
    val scope: String, // "province", "district:BCM", "circuit:BCM-ELC", "self:<uid>"
    val reason: String? = null,
)

@Serializable
data class AssignGrantRequest(
    val grant: Grant,
    val scope: String,
    val reason: String? = null,
)

@Serializable
data class CreateProgrammeRequest(
    val code: String,
    val title: String,
    val description: String,
    val certificate_code: String,
    val badge_name: String? = null,
    val activity_type: CptdActivityType,
    val cptd_points: Int,
    val duration_days: Int = 1,
    val sace_endorsed: Boolean = false,
    val requires_evidence: Boolean = true,
    val district_code: String? = null,
)

@Serializable
data class CreateSessionRequest(
    val programme_id: String,
    val title: String,
    val district_code: String,
    val cmc_code: String? = null,
    val starts_at: Long,
    val ends_at: Long,
    val max_participants: Int = 60,
)

@Serializable
data class AttendanceCheckInRequest(
    val check_in_code: String,
    val client_request_id: String? = null, // idempotency key for offline sync
)

@Serializable
data class SubmitEvidenceRequest(
    val enrollment_id: String,
    val title: String,
    val reflection: String,
    val file_name: String? = null,
    val mime_type: String? = null,
    val file_size_bytes: Long? = null,
    val client_request_id: String? = null, // idempotency key for offline sync
)

@Serializable
data class ReviewEvidenceRequest(
    val decision: EvidenceStatus, // Approved or Rejected
    val note: String? = null,
)

@Serializable
data class OfflineSyncItem(
    val client_request_id: String,
    val kind: String, // "checkin" or "evidence"
    val session_id: String? = null,
    val check_in_code: String? = null,
    val enrollment_id: String? = null,
    val title: String? = null,
    val reflection: String? = null,
)

@Serializable
data class OfflineSyncResultItem(
    val client_request_id: String,
    val status: String, // "applied", "duplicate_ignored", "rejected"
    val message: String,
)

@Serializable
data class OfflineSyncBatchResponse(
    val results: List<OfflineSyncResultItem>,
)
