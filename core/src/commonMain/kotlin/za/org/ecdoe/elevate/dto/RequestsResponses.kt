@file:Suppress("PropertyName")

package za.org.ecdoe.elevate.dto

import kotlinx.serialization.Serializable
import za.org.ecdoe.elevate.Designation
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
)

@Serializable
data class SignupRequest(
    val email: String = "example@domain.org",
    val username: String = "someone",
    val password: String = "something",
) {

    companion object {
        fun toJson(request: SignupRequest) = Codec.jsonCodec.encodeToString<SignupRequest>(request)
        fun fromJson(json: String): SignupRequest {
            return Codec.jsonCodec.decodeFromString<SignupRequest>(json)
        }
    }
}

@Serializable
data class UpdatePasswordRequest(
    val id: UserId,
    val password: String,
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
    val contact_emails: List<Email>?

) {
    companion object {
        fun toJson(request: UpdateProfileRequest) =
            Codec.jsonCodec.encodeToString<UpdateProfileRequest>(request)

        fun fromJson(json: String): UpdateProfileRequest {
            return Codec.jsonCodec.decodeFromString<UpdateProfileRequest>(json)
        }
    }
}