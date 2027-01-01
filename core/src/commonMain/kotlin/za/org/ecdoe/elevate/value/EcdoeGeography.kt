package za.org.ecdoe.elevate.value

import kotlinx.serialization.Serializable

@Serializable
data class CircuitManagementCenterInfo(
    val code: String,
    val name: String,
    val districtCode: String,
    val districtName: String,
)

@Serializable
data class SchoolInfo(
    val emisNumber: String,
    val name: String,
    val cmcCode: String,
    val districtCode: String,
    val phase: String,
)

/**
 * Structured Eastern Cape Department of Education geography catalog.
 * Replaces free-text circuit names so permissions and reports can be scoped reliably.
 */
object EcdoeGeography {
    val districtCodes: Map<String, String> = mapOf(
        "HO" to "Head Office",
        "ANE" to "Alfred Nzo East",
        "ANW" to "Alfred Nzo West",
        "AME" to "Amathole East",
        "AMW" to "Amathole West",
        "BCM" to "Buffalo City Metropolitan",
        "CHE" to "Chris Hani East",
        "CHW" to "Chris Hani West",
        "NMB" to "Nelson Mandela Bay",
        "JG" to "Joe Gqabi",
        "SB" to "Sarah Baartman",
        "ORTI" to "OR Tambo Inland",
        "ORTC" to "OR Tambo Coastal",
    )

    val circuits: List<CircuitManagementCenterInfo> = listOf(
        CircuitManagementCenterInfo("ANE-MBZ", "Mbizana CMC", "ANE", "Alfred Nzo East"),
        CircuitManagementCenterInfo("ANE-NTB", "Ntabankulu CMC", "ANE", "Alfred Nzo East"),
        CircuitManagementCenterInfo("ANW-MTT", "Matatiele CMC", "ANW", "Alfred Nzo West"),
        CircuitManagementCenterInfo("ANW-MFA", "Mount Frere CMC", "ANW", "Alfred Nzo West"),
        CircuitManagementCenterInfo("AME-BUT", "Butterworth CMC", "AME", "Amathole East"),
        CircuitManagementCenterInfo("AME-DTT", "Dutywa CMC", "AME", "Amathole East"),
        CircuitManagementCenterInfo("AMW-KWT", "King William's Town CMC", "AMW", "Amathole West"),
        CircuitManagementCenterInfo("AMW-FTB", "Fort Beaufort CMC", "AMW", "Amathole West"),
        CircuitManagementCenterInfo("BCM-ELC", "East London Central CMC", "BCM", "Buffalo City Metropolitan"),
        CircuitManagementCenterInfo("BCM-MDT", "Mdantsane CMC", "BCM", "Buffalo City Metropolitan"),
        CircuitManagementCenterInfo("CHE-NGQ", "Ngcobo CMC", "CHE", "Chris Hani East"),
        CircuitManagementCenterInfo("CHE-COF", "Cofimvaba CMC", "CHE", "Chris Hani East"),
        CircuitManagementCenterInfo("CHW-QWN", "Komani (Queenstown) CMC", "CHW", "Chris Hani West"),
        CircuitManagementCenterInfo("CHW-CRD", "Cradock CMC", "CHW", "Chris Hani West"),
        CircuitManagementCenterInfo("NMB-GQB", "Gqeberha Central CMC", "NMB", "Nelson Mandela Bay"),
        CircuitManagementCenterInfo("NMB-UIT", "Kariega (Uitenhage) CMC", "NMB", "Nelson Mandela Bay"),
        CircuitManagementCenterInfo("JG-ALN", "Aliwal North CMC", "JG", "Joe Gqabi"),
        CircuitManagementCenterInfo("JG-STR", "Sterkspruit CMC", "JG", "Joe Gqabi"),
        CircuitManagementCenterInfo("SB-MKT", "Makhanda CMC", "SB", "Sarah Baartman"),
        CircuitManagementCenterInfo("SB-GRT", "Graaff-Reinet CMC", "SB", "Sarah Baartman"),
        CircuitManagementCenterInfo("ORTI-MTH", "Mthatha Central CMC", "ORTI", "OR Tambo Inland"),
        CircuitManagementCenterInfo("ORTI-TLO", "Tsolo CMC", "ORTI", "OR Tambo Inland"),
        CircuitManagementCenterInfo("ORTC-LSK", "Lusikisiki CMC", "ORTC", "OR Tambo Coastal"),
        CircuitManagementCenterInfo("ORTC-LIB", "Libode CMC", "ORTC", "OR Tambo Coastal"),
    )

    val schools: List<SchoolInfo> = listOf(
        SchoolInfo("200200101", "Bisho High School", "BCM-ELC", "BCM", "Secondary"),
        SchoolInfo("200200214", "Mdantsane Technical Secondary", "BCM-MDT", "BCM", "Secondary"),
        SchoolInfo("200200388", "Stirling Primary School", "BCM-ELC", "BCM", "Primary"),
        SchoolInfo("200100112", "Gqeberha Comprehensive School", "NMB-GQB", "NMB", "Combined"),
        SchoolInfo("200100450", "Kariega Primary School", "NMB-UIT", "NMB", "Primary"),
        SchoolInfo("200500203", "Mbizana Senior Secondary", "ANE-MBZ", "ANE", "Secondary"),
        SchoolInfo("200600178", "Lusikisiki Village Primary", "ORTC-LSK", "ORTC", "Primary"),
        SchoolInfo("200400319", "Makhanda Combined School", "SB-MKT", "SB", "Combined"),
        SchoolInfo("200700142", "Mthatha High School", "ORTI-MTH", "ORTI", "Secondary"),
    )

    fun districtCodeOf(jurisdiction: EducationJurisdiction): String? = when (jurisdiction) {
        EducationJurisdiction.Unspecified -> null
        EducationJurisdiction.HeadOffice -> "HO"
        EducationJurisdiction.District.ANE -> "ANE"
        EducationJurisdiction.District.ANW -> "ANW"
        EducationJurisdiction.District.AME -> "AME"
        EducationJurisdiction.District.AMW -> "AMW"
        EducationJurisdiction.District.BCM -> "BCM"
        EducationJurisdiction.District.CHE -> "CHE"
        EducationJurisdiction.District.CHW -> "CHW"
        EducationJurisdiction.District.NMB -> "NMB"
        EducationJurisdiction.District.JG -> "JG"
        EducationJurisdiction.District.SB -> "SB"
        EducationJurisdiction.District.ORTI -> "ORTI"
        EducationJurisdiction.District.ORTC -> "ORTC"
        is EducationJurisdiction.CircuitManagementCenter -> findCircuit(jurisdiction.jurisdiction)?.districtCode
    }

    fun findCircuit(codeOrName: String): CircuitManagementCenterInfo? = circuits.firstOrNull {
        it.code.equals(codeOrName.trim(), ignoreCase = true) ||
            it.name.equals(codeOrName.trim(), ignoreCase = true)
    }

    fun circuitsInDistrict(districtCode: String): List<CircuitManagementCenterInfo> =
        circuits.filter { it.districtCode.equals(districtCode.trim(), ignoreCase = true) }

    fun findSchoolByEmis(emis: String): SchoolInfo? =
        schools.firstOrNull { it.emisNumber == emis.trim() }
}
