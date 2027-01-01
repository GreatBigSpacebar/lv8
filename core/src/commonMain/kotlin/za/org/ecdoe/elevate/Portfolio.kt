package za.org.ecdoe.elevate

import kotlinx.serialization.Serializable
import za.org.ecdoe.elevate.learning.CptdActivityType
import za.org.ecdoe.elevate.value.UserId

@Serializable
data class Portfolio(
    val userId: UserId,
    val certificates: List<String>,
    val badges: List<String>,
)

@Serializable
data class Certificate(
    val code: String,
    val name: String,
    val description: String,
    val prerequisites: Set<String>,
    val cptdPoints: Int = 15,
    val activityType: CptdActivityType = CptdActivityType.Type3ExternallyInitiated,
    val durationDays: Int = 1,
    val saceEndorsed: Boolean = false,
)

@Serializable
data class Badge(
    val name: String,
    val category: String,
    val description: String,
    val cptdPoints: Int = 0,
)

object ElevateCatalog {
    val certificates: List<Certificate> = listOf(
        Certificate(
            code = "EC-FND-101",
            name = "Public Service Orientation & Ethics",
            description = "Foundational induction covering ECDOE governance, public administration standards, and learner safeguarding.",
            prerequisites = emptySet(),
            cptdPoints = 15,
            activityType = CptdActivityType.Type3ExternallyInitiated,
            durationDays = 1,
        ),
        Certificate(
            code = "EC-DIG-102",
            name = "Digital Classroom Literacy",
            description = "Practical integration of productivity suites, digital lesson planning, and offline-resilient classroom tools.",
            prerequisites = emptySet(),
            cptdPoints = 20,
            activityType = CptdActivityType.Type1TeacherInitiated,
            durationDays = 2,
        ),
        Certificate(
            code = "EC-CUR-201",
            name = "CAPS Assessment Moderation",
            description = "Structured techniques for designing, calibrating, and moderating school-based assessments.",
            prerequisites = setOf("EC-FND-101"),
            cptdPoints = 30,
            activityType = CptdActivityType.Type2SchoolInitiated,
            durationDays = 3,
        ),
        Certificate(
            code = "EC-LED-202",
            name = "Circuit Instructional Leadership",
            description = "Data-informed school improvement planning, teacher coaching cycles, and circuit-level oversight.",
            prerequisites = setOf("EC-FND-101", "EC-CUR-201"),
            cptdPoints = 45,
            activityType = CptdActivityType.Type3ExternallyInitiated,
            durationDays = 6,
            saceEndorsed = true,
        ),
        Certificate(
            code = "EC-INC-203",
            name = "Inclusive Education & SIAS Implementation",
            description = "Applying Screening, Identification, Assessment, and Support protocols across mainstream and special schools.",
            prerequisites = setOf("EC-FND-101"),
            cptdPoints = 25,
            activityType = CptdActivityType.Type2SchoolInitiated,
            durationDays = 2,
        ),
        Certificate(
            code = "EC-DIG-301",
            name = "Blended Learning Programme Design",
            description = "Designing hybrid professional development pathways with formative checkpoints for rural and urban districts.",
            prerequisites = setOf("EC-DIG-102", "EC-CUR-201"),
            cptdPoints = 30,
            activityType = CptdActivityType.Type3ExternallyInitiated,
            durationDays = 4,
        ),
    )

    val badges: List<Badge> = listOf(
        Badge(
            name = "SACE Verified Educator",
            category = "Compliance",
            description = "Confirmed active South African Council for Educators registration linked to profile.",
        ),
        Badge(
            name = "District Mentor",
            category = "Leadership",
            description = "Completed peer coaching assignments across at least two schools in an education district.",
            cptdPoints = 10,
        ),
        Badge(
            name = "Assessment Moderator",
            category = "Curriculum",
            description = "Participated in provincial or circuit-level moderation panels.",
            cptdPoints = 10,
        ),
        Badge(
            name = "Digital Champion",
            category = "Technology",
            description = "Facilitated digital literacy workshops supporting educators in adopting blended tools.",
            cptdPoints = 10,
        ),
        Badge(
            name = "Inclusive Practice Advocate",
            category = "Support",
            description = "Documented SIAS accommodation plans improving learner retention and participation.",
            cptdPoints = 10,
        ),
        Badge(
            name = "Data Stewardship",
            category = "Administration",
            description = "Maintained verified EMIS, attendance, and personnel records with complete accuracy.",
        ),
    )

    fun findCertificate(code: String): Certificate? = certificates.find { it.code == code }
    fun findBadge(name: String): Badge? = badges.find { it.name == name }

    fun missingPrerequisites(portfolio: Portfolio, certificate: Certificate): Set<String> =
        certificate.prerequisites.filterNot { it in portfolio.certificates }.toSet()
}
