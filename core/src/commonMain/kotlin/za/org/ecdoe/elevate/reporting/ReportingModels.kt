package za.org.ecdoe.elevate.reporting

import kotlinx.serialization.Serializable

/**
 * Aggregated compliance report scoped to the viewer's district/CMC/province.
 * Equity counts below [SMALL_GROUP_THRESHOLD] are suppressed to prevent re-identification.
 */
@Serializable
data class DistrictComplianceReport(
    val scopeLabel: String,
    val generatedAt: Long,
    val totalAccounts: Int,
    val activeAccounts: Int,
    val verifiedSaceCount: Int,
    val verifiedPersalCount: Int,
    val pendingEvidenceCount: Int,
    val averageCptdPoints: Double,
    val cptdTargetPoints: Int = 150,
    val circuitCoverage: List<CircuitCoverageRow>,
    val certificateCoverage: List<CertificateCoverageRow>,
    val equityByDesignation: List<SuppressedBucket>,
    val equityByGender: List<SuppressedBucket>,
    val equityByEthnicity: List<SuppressedBucket>,
    val equityByDisability: List<SuppressedBucket>,
    val disclaimer: String =
        "CPTD totals are indicative only (SACE holds the official record). Counts below 5 are suppressed for privacy.",
)

@Serializable
data class CircuitCoverageRow(
    val districtCode: String,
    val cmcLabel: String,
    val totalEducators: Int,
    val averageCptdPoints: Double,
    val moderationCertifiedCount: Int,
    val pendingEvidenceCount: Int,
)

@Serializable
data class CertificateCoverageRow(
    val code: String,
    val title: String,
    val activeAwards: Int,
    val coveragePercent: Double,
)

@Serializable
data class SuppressedBucket(
    val label: String,
    val countDisplay: String,
    val suppressed: Boolean,
)

object ReportingPrivacy {
    const val SMALL_GROUP_THRESHOLD = 5

    fun suppress(label: String, count: Int): SuppressedBucket =
        if (count in 1 until SMALL_GROUP_THRESHOLD) {
            SuppressedBucket(label = label, countDisplay = "<$SMALL_GROUP_THRESHOLD", suppressed = true)
        } else {
            SuppressedBucket(label = label, countDisplay = count.toString(), suppressed = false)
        }
}
