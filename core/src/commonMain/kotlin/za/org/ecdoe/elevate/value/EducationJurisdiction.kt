package za.org.ecdoe.elevate.value

import kotlinx.serialization.Serializable

@Serializable
sealed class EducationJurisdiction(open val jurisdiction: String) {
    @Serializable
    data object Unspecified : EducationJurisdiction("unspecified")

    @Serializable
    data object HeadOffice : EducationJurisdiction("Head Office")

    @Serializable
    sealed class District(override val jurisdiction: String) : EducationJurisdiction(jurisdiction) {
        @Serializable data object ANE : District("Alfred Nzo East")
        @Serializable data object ANW : District("Alfred Nzo West")
        @Serializable data object AME : District("Amathole East")
        @Serializable data object AMW : District("Amathole West")
        @Serializable data object BCM : District("Buffalo City Metropolitan")
        @Serializable data object CHE : District("Chris Hani East")
        @Serializable data object CHW : District("Chris Hani West")
        @Serializable data object NMB : District("Nelson Mandela Bay")
        @Serializable data object JG : District("Joe Gqabi")
        @Serializable data object SB : District("Sarah Baartman")
        @Serializable data object ORTI : District("OR Tambo Inland")
        @Serializable data object ORTC : District("OR Tambo Coastal")

        companion object {
            val all: List<District> = listOf(ANE, ANW, AME, AMW, BCM, CHE, CHW, NMB, JG, SB, ORTI, ORTC)
        }
    }

    @Serializable
    data class CircuitManagementCenter(override val jurisdiction: String) :
        EducationJurisdiction(jurisdiction)

    companion object {
        enum class Category {
            District,
            HeadOffice,
            Circuit,
            Unspecified;

            val EducationJurisdiction.category: Category
                get() = when (this) {
                    is CircuitManagementCenter -> Circuit
                    is EducationJurisdiction.District -> District
                    is EducationJurisdiction.HeadOffice -> HeadOffice
                    else -> Unspecified
                }
        }

        const val JurisdictionMaxLength = 60

        fun parse(value: String): EducationJurisdiction = when (value.trim()) {
            Unspecified.jurisdiction, "" -> Unspecified
            HeadOffice.jurisdiction -> HeadOffice
            District.ANE.jurisdiction -> District.ANE
            District.ANW.jurisdiction -> District.ANW
            District.AME.jurisdiction -> District.AME
            District.AMW.jurisdiction -> District.AMW
            District.BCM.jurisdiction -> District.BCM
            District.CHE.jurisdiction -> District.CHE
            District.CHW.jurisdiction -> District.CHW
            District.NMB.jurisdiction -> District.NMB
            District.JG.jurisdiction -> District.JG
            District.SB.jurisdiction -> District.SB
            District.ORTI.jurisdiction -> District.ORTI
            District.ORTC.jurisdiction -> District.ORTC
            else -> CircuitManagementCenter(value.trim())
        }
    }
}

typealias Jurisdiction = EducationJurisdiction
