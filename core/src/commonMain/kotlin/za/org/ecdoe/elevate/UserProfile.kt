package za.org.ecdoe.elevate

import kotlinx.serialization.Serializable
import za.org.ecdoe.elevate.value.Contact
import za.org.ecdoe.elevate.value.EducationJurisdiction
import za.org.ecdoe.elevate.value.Email
import za.org.ecdoe.elevate.value.Ethnicity
import za.org.ecdoe.elevate.value.Gender
import za.org.ecdoe.elevate.value.Jurisdiction

/**
 * Represents comprehensive personal, demographic, and professional profile details of a user.
 *
 * Holds identity names, birth dates, demographic parameters, professional registration numbers
 * (SACE, PERSAL), educational jurisdiction, and contact records.
 *
 * Example:
 * ```kotlin
 * val profile = UserProfile(
 *     firstNames = listOf("Jane", "Mary"),
 *     familyName = "Doe",
 *     designation = Designation.Educator.DOE,
 *     jurisdiction = EducationJurisdiction.District.ANE
 * )
 * ```
 *
 * @property firstNames List of first/given names of the user.
 * @property familyName The family name or surname of the user.
 * @property dateOfBirth Date of birth expressed in epoch milliseconds.
 * @property ethnicity Demographic ethnicity of the user.
 * @property gender Gender identity of the user.
 * @property isDisabled Indicates whether the user has a registered disability status.
 * @property designation Professional role classification (e.g. educator, official, general).
 * @property saceNumber South African Council for Educators (SACE) registration number, if applicable.
 * @property persalNumber Personnel and Salary System (PERSAL) employment number, if applicable.
 * @property jurisdiction Educational administrative area or district assigned to the user.
 * @property contactNumbers List of telephone contact numbers associated with the profile.
 * @property contactEmails List of additional contact email addresses for the user.
 */
@Serializable
data class UserProfile(
    var firstNames: List<String> = listOf("User", "Profile"),
    var familyName: String = "Account",

    var dateOfBirth: Long = 0L,
    var ethnicity: Ethnicity = Ethnicity.African,
    var gender: Gender = Gender.Other,
    var isDisabled: Boolean = false,

    var designation: Designation = Designation.Unspecified,
    var saceNumber: String = "0724485693",
    var persalNumber: String = "0724485693",
    var jurisdiction: Jurisdiction = EducationJurisdiction.HeadOffice,

    var contactNumbers: List<Contact> = emptyList(),
    var contactEmails: List<Email> = emptyList(),
) {
    companion object {
        /** Maximum character length allowed for an individual first name entry. */
        const val FirstNameMaxLength = 20

        /** Maximum character length allowed for the family name / surname entry. */
        const val FamilyNameMaxLength = 30
    }
}
