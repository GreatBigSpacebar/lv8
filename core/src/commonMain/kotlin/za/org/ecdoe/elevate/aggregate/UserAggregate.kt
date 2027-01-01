package za.org.ecdoe.elevate.aggregate

import kotlinx.serialization.Serializable
import za.org.ecdoe.elevate.Designation
import za.org.ecdoe.elevate.UserCredentials
import za.org.ecdoe.elevate.UserProfile
import za.org.ecdoe.elevate.UserStatus
import za.org.ecdoe.elevate.value.Contact
import za.org.ecdoe.elevate.value.Email
import za.org.ecdoe.elevate.value.Ethnicity
import za.org.ecdoe.elevate.value.Gender
import za.org.ecdoe.elevate.value.Jurisdiction
import za.org.ecdoe.elevate.value.UserId
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

@Serializable
data class UserAggregate @OptIn(ExperimentalUuidApi::class) constructor(
    val id: UserId,
    val credentials: UserCredentials,
    val profile: UserProfile,
    val status: UserStatus,
) {
    val fullName: String
        get() = (profile.firstNames.map { it.trim() } + profile.familyName)
            .filter { it.isNotBlank() }
            .joinToString(" ")

    val firstName: String
        get() = profile.firstNames.firstOrNull()?.trim()?.ifBlank { null } ?: credentials.username

    fun isActive(): Boolean = status == UserStatus.Active
    fun isLocked(): Boolean = status == UserStatus.Locked
    fun isSuspended(): Boolean = status == UserStatus.Suspended
    fun isArchived(): Boolean = status == UserStatus.Archived
    fun isDeleted(): Boolean = status == UserStatus.Deleted

    fun withUpdatedProfile(
        firstNames: List<String>? = null,
        familyName: String? = null,
        dateOfBirth: Long? = null,
        ethnicity: Ethnicity? = null,
        gender: Gender? = null,
        isDisabled: Boolean? = null,
        designation: Designation? = null,
        saceNumber: String? = null,
        persalNumber: String? = null,
        jurisdiction: Jurisdiction? = null,
        contactNumbers: List<Contact>? = null,
        contactEmails: List<Email>? = null,
        schoolEmis: String? = null,
        saceVerification: za.org.ecdoe.elevate.VerificationStatus? = null,
        persalVerification: za.org.ecdoe.elevate.VerificationStatus? = null,
    ): UserAggregate = copy(
        profile = profile.copy(
            firstNames = (firstNames ?: profile.firstNames).map { it.trim() },
            familyName = familyName ?: profile.familyName,
            dateOfBirth = dateOfBirth ?: profile.dateOfBirth,
            ethnicity = ethnicity ?: profile.ethnicity,
            gender = gender ?: profile.gender,
            isDisabled = isDisabled ?: profile.isDisabled,
            designation = designation ?: profile.designation,
            saceNumber = saceNumber ?: profile.saceNumber,
            persalNumber = persalNumber ?: profile.persalNumber,
            jurisdiction = jurisdiction ?: profile.jurisdiction,
            contactNumbers = contactNumbers ?: profile.contactNumbers,
            contactEmails = contactEmails ?: profile.contactEmails,
            schoolEmis = schoolEmis ?: profile.schoolEmis,
            saceVerification = saceVerification ?: profile.saceVerification,
            persalVerification = persalVerification ?: profile.persalVerification,
        ),
    )

    fun withUpdatedCredentials(
        username: String? = null,
        email: Email? = null,
    ): UserAggregate = copy(
        credentials = credentials.copy(
            username = username ?: credentials.username,
            email = email ?: credentials.email,
        ),
    )

    fun withUpdatedStatus(status: UserStatus? = null): UserAggregate =
        copy(status = status ?: this.status)

    companion object {
        @OptIn(ExperimentalUuidApi::class)
        fun default(): UserAggregate = UserAggregate(
            id = UserId(Uuid.generateV7()),
            credentials = UserCredentials.default(),
            profile = UserProfile.default(),
            status = UserStatus.Active,
        )
    }
}

typealias User = UserAggregate
