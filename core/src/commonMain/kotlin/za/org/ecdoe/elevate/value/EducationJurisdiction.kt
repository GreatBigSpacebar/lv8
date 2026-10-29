package za.org.ecdoe.elevate.value

import kotlinx.serialization.Serializable

/**
 * Represents administrative levels and geographical areas of authority within the Department of Education.
 *
 * This hierarchy includes central Head Office, specific education districts, and Circuit Management Centers (CMC).
 *
 * Example:
 * ```kotlin
 * val district: EducationJurisdiction = EducationJurisdiction.District.ANE
 * val isHeadOffice = district is EducationJurisdiction.HeadOffice
 * ```
 *
 * @property jurisdiction The descriptive name of the specific administrative area.
 */
@Serializable
sealed class EducationJurisdiction(open val jurisdiction: String) {

    /** Unspecified or undefined jurisdiction. */
    data object Unspecified : EducationJurisdiction("unspecified")

    /** The central Head Office of the Department of Education. */
    data object HeadOffice : EducationJurisdiction("Head Office")

    /**
     * Represents a specific educational district within the province.
     *
     * @property jurisdiction The full name of the district.
     */
    sealed class District(override val jurisdiction: String) : EducationJurisdiction(jurisdiction) {

        /** Alfred Nzo East district. */
        data object ANE : District("Alfred Nzo East")

        /** Alfred Nzo West district. */
        data object ANW : District("Alfred Nzo West")

        /** Amathole East district. */
        data object AME : District("Amathole East")

        /** Amathole West district. */
        data object AMW : District("Amathole West")

        /** Buffalo City Metropolitan district. */
        data object BCM : District("Buffalo City Metropolitan")

        /** Chris Hani East district. */
        data object CHE : District("Chris Hani East")

        /** Chris Hani West district. */
        data object CHW : District("Chris Hani West")

        /** Nelson Mandela Bay district. */
        data object NMB : District("Nelson Mandela Bay")

        /** Joe Gqabi district. */
        data object JG : District("Joe Gqabi")

        /** Sarah Baartman district. */
        data object SB : District("Sarah Baartman")

        /** OR Tambo Inland district. */
        data object ORTI : District("OR Tambo Inland")

        /** OR Tambo Coastal district. */
        data object ORTC : District("OR Tambo Coastal")
    }

    /**
     * A Circuit Management Center (CMC) representing a local administrative unit within a district.
     *
     * @property jurisdiction The name of the Circuit Management Center.
     */
    data class CircuitManagementCenter(override val jurisdiction: String) :
        EducationJurisdiction(jurisdiction)

    companion object {
        /** Broad categories for grouping educational jurisdictions. */
        enum class Category {
            /** District-level administrative area. */
            District,

            /** Central Head Office administration. */
            HeadOffice,

            /** Circuit Management Center administration. */
            Circuit,

            /** Unspecified or unknown administrative category. */
            Unspecified;

            companion object

            /**
             * Resolves the [Category] for an [EducationJurisdiction].
             *
             * Example:
             * ```kotlin
             * val category = with(EducationJurisdiction.Companion) {
             *     EducationJurisdiction.District.ANE.category
             * } // Category.District
             * ```
             */
            val EducationJurisdiction.category: Category
                get() = when (this) {
                    is CircuitManagementCenter -> Circuit
                    is District -> District
                    is HeadOffice -> HeadOffice
                    else -> Unspecified
                }
        }

        /** The maximum allowed character length for a jurisdiction name. */
        const val JurisdictionMaxLength = 60
    }
}

/** Type alias for [EducationJurisdiction]. */
typealias Jurisdiction = EducationJurisdiction
