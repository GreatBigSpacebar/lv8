package za.org.ecdoe.elevate

import kotlinx.serialization.Serializable
import za.org.ecdoe.elevate.value.Contact
import za.org.ecdoe.elevate.value.EducationJurisdiction
import za.org.ecdoe.elevate.value.Email
import za.org.ecdoe.elevate.value.Ethnicity
import za.org.ecdoe.elevate.value.Gender
import za.org.ecdoe.elevate.value.Jurisdiction
import za.org.ecdoe.elevate.value.email
import za.org.ecdoe.elevate.value.tel
import kotlin.time.Clock

@Serializable
data class UserProfile(
    var firstNames: List<String>,
    var familyName: String,
    var dateOfBirth: Long,

    var ethnicity: Ethnicity,
    var gender: Gender,
    var isDisabled: Boolean,

    var designation: Designation,
    var saceNumber: String?,
    var persalNumber: String?,
    var jurisdiction: Jurisdiction,

    var contactNumbers: List<Contact>,
    var contactEmails: List<Email>,
) {
    companion object {
        const val FirstNameMaxLength = 20
        const val FamilyNameMaxLength = 30

        fun default() = UserProfile(
            firstNames = listOf("John", "Micheal"),
            familyName = "Doe",
            dateOfBirth = Clock.System.now().epochSeconds,
            ethnicity = Ethnicity.African,
            gender = Gender.Other,
            isDisabled = false,
            designation = Designation.Unspecified,
            saceNumber = null,
            persalNumber = null,
            jurisdiction = EducationJurisdiction.HeadOffice,
            contactNumbers = emptyList(),
            contactEmails = emptyList(),
        )
    }
}
