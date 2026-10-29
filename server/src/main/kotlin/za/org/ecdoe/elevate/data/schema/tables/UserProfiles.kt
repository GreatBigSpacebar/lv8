package za.org.ecdoe.elevate.data.schema.tables

import org.jetbrains.exposed.v1.core.ReferenceOption
import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.core.VarCharColumnType
import za.org.ecdoe.elevate.value.Ethnicity
import za.org.ecdoe.elevate.UserProfile
import za.org.ecdoe.elevate.value.EducationJurisdiction
import za.org.ecdoe.elevate.value.Gender

object UserProfiles : Table() {
    val id = uuid(Columns.ID).uniqueIndex()

    val first_names = array(Columns.FIRST_NAMES, VarCharColumnType(UserProfile.FirstNameMaxLength))
    val family_name = varchar(Columns.FAMILY_NAME, UserProfile.FamilyNameMaxLength)
    val date_of_birth = long(Columns.DATE_OF_BIRTH)

    val ethnicity = enumeration(Columns.ETHNICITY, Ethnicity::class)
    val gender = enumeration(Columns.GENDER, Gender::class)
    val is_disabled = bool(Columns.DISABILITY)

    val designation = varchar(Columns.DESIGNATION, 24)
    val sace_number = varchar(Columns.SACE_NUMBER, 14).uniqueIndex().nullable().default(null)
    val persal_number = varchar(Columns.PERSAL_NUMBER, 14).uniqueIndex().nullable().default(null)
    val jurisdiction =
        varchar(Columns.JURISDICTION, EducationJurisdiction.JurisdictionMaxLength).nullable()

    val contact_numbers = array<String>(Columns.CONTACT_NUMBERS).default(emptyList())
    val contact_emails = array<String>(Columns.CONTACT_EMAILS).default(emptyList())

    override val primaryKey = PrimaryKey(id)

    init {
        foreignKey(
            id to UserAccounts.id,
            onDelete = ReferenceOption.CASCADE
        )
    }

    internal object Columns {
        const val ID = "id"
        const val FIRST_NAMES = "first_names"
        const val FAMILY_NAME = "family_name"

        const val DATE_OF_BIRTH = "date_of_birth"
        const val ETHNICITY = "ethnicity"
        const val GENDER = "gender"
        const val DISABILITY = "disability"

        const val DESIGNATION = "designation"
        const val SACE_NUMBER = "sace_number"
        const val PERSAL_NUMBER = "persal_number"
        const val JURISDICTION = "jurisdiction"

        const val CONTACT_NUMBERS = "contact_numbers"
        const val CONTACT_EMAILS = "contact_emails"

    }
}