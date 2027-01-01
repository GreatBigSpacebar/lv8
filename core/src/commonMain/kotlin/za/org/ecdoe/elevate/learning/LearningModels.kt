package za.org.ecdoe.elevate.learning

import kotlinx.serialization.Serializable

/** SACE CPTD activity categories (indicative tracking; SACE holds the official record). */
@Serializable
enum class CptdActivityType(val label: String) {
    Type1TeacherInitiated("Type 1 · Teacher-initiated"),
    Type2SchoolInitiated("Type 2 · School-initiated"),
    Type3ExternallyInitiated("Type 3 · Externally / Department-initiated"),
}

@Serializable
enum class AwardKind {
    Certificate,
    Badge,
}

@Serializable
enum class AwardStatus {
    Active,
    Revoked,
}

/** Record-based award replacing plain string code lists. */
@Serializable
data class AwardRecord(
    val id: String,
    val userId: String,
    val kind: AwardKind,
    val code: String,
    val title: String,
    val points: Int,
    val activityType: CptdActivityType? = null,
    val awarderUserId: String? = null,
    val status: AwardStatus = AwardStatus.Active,
    val issuedAt: Long,
    val revokedAt: Long? = null,
    val revocationReason: String? = null,
    val verificationCode: String,
    val sourceEnrollmentId: String? = null,
)

@Serializable
data class Programme(
    val id: String,
    val code: String,
    val title: String,
    val description: String,
    val certificateCode: String,
    val badgeName: String? = null,
    val activityType: CptdActivityType,
    val cptdPoints: Int,
    val durationDays: Int = 1,
    val saceEndorsed: Boolean = false,
    val requiresEvidence: Boolean = true,
    val districtCode: String? = null, // null = province-wide
)

@Serializable
data class WorkshopSession(
    val id: String,
    val programmeId: String,
    val title: String,
    val districtCode: String,
    val cmcCode: String? = null,
    val facilitatorUserId: String,
    val startsAt: Long,
    val endsAt: Long,
    val checkInCode: String,
    val maxParticipants: Int = 60,
)

@Serializable
enum class EnrollmentStatus {
    Enrolled,
    Attended,
    Completed,
    Withdrawn,
}

@Serializable
data class Enrollment(
    val id: String,
    val sessionId: String,
    val programmeId: String,
    val userId: String,
    val status: EnrollmentStatus,
    val attendedAt: Long? = null,
    val createdAt: Long,
)

@Serializable
enum class EvidenceStatus {
    Pending,
    Approved,
    Rejected,
}

@Serializable
data class EvidenceSubmission(
    val id: String,
    val enrollmentId: String,
    val userId: String,
    val title: String,
    val reflection: String,
    val fileName: String? = null,
    val mimeType: String? = null,
    val fileSizeBytes: Long? = null,
    val status: EvidenceStatus = EvidenceStatus.Pending,
    val reviewerUserId: String? = null,
    val reviewNote: String? = null,
    val submittedAt: Long,
    val reviewedAt: Long? = null,
)

/** Indicative 3-year CPTD cycle summary (target: 150 points per SACE 2014 handbook). */
@Serializable
data class CptdCycleSummary(
    val userId: String,
    val cycleStartEpoch: Long,
    val cycleEndEpoch: Long,
    val targetPoints: Int = 150,
    val totalPoints: Int,
    val type1Points: Int,
    val type2Points: Int,
    val type3Points: Int,
    val disclaimer: String =
        "Indicative total only. SACE holds the official CPTD record; confirm current point values with SACE.",
)

/** Minimal public verification response for QR links — exposes no sensitive PII. */
@Serializable
data class CredentialVerificationResponse(
    val verificationCode: String,
    val status: AwardStatus,
    val kind: AwardKind,
    val code: String,
    val title: String,
    val recipientDisplayName: String,
    val issuedAt: Long,
    val revokedAt: Long? = null,
)

object UploadPolicy {
    const val MAX_UPLOAD_BYTES: Long = 10L * 1024L * 1024L // 10 MB
    val ALLOWED_MIME_TYPES: Set<String> = setOf(
        "application/pdf",
        "image/png",
        "image/jpeg",
        "text/plain",
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
    )
}
