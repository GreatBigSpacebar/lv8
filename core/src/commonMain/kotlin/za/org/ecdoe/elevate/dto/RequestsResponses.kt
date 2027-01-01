@file:Suppress("PropertyName")

package za.org.ecdoe.elevate.dto

import kotlinx.serialization.Serializable
import za.org.ecdoe.elevate.Designation
import za.org.ecdoe.elevate.Portfolio
import za.org.ecdoe.elevate.UserStatus
import za.org.ecdoe.elevate.aggregate.UserAggregate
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
)

@Serializable
data class ArchiveUsersRequest(
    val ids: Set<UserId>,
)

@Serializable
data class PurgeArchivedRequest(
    val before_epoch_seconds: Long,
)

@Serializable
data class PortfolioActionRequest(
    val value: String, // certificate code or badge name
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
    val ts_created: Long? = null,
    val ts_updated: Long? = null,
    val update_password: Boolean = false,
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
)
