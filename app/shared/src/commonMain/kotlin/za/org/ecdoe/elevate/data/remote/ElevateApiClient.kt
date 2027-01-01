package za.org.ecdoe.elevate.data.remote

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import za.org.ecdoe.elevate.aggregate.UserAggregate
import za.org.ecdoe.elevate.auth.AuditLogEntry
import za.org.ecdoe.elevate.dto.ApiErrorResponse
import za.org.ecdoe.elevate.dto.AssignRoleRequest
import za.org.ecdoe.elevate.dto.AttendanceCheckInRequest
import za.org.ecdoe.elevate.dto.AuthResponse
import za.org.ecdoe.elevate.dto.ChangePasswordRequest
import za.org.ecdoe.elevate.dto.CreateInviteRequest
import za.org.ecdoe.elevate.dto.InviteSummaryDto
import za.org.ecdoe.elevate.dto.LoginRequest
import za.org.ecdoe.elevate.dto.MessageResponse
import za.org.ecdoe.elevate.dto.OfflineSyncBatchResponse
import za.org.ecdoe.elevate.dto.OfflineSyncItem
import za.org.ecdoe.elevate.dto.PasswordResetConfirmDto
import za.org.ecdoe.elevate.dto.PasswordResetRequestDto
import za.org.ecdoe.elevate.dto.PortfolioActionRequest
import za.org.ecdoe.elevate.dto.ReviewEvidenceRequest
import za.org.ecdoe.elevate.dto.SignupRequest
import za.org.ecdoe.elevate.dto.SignupSettingsResponse
import za.org.ecdoe.elevate.dto.SubmitEvidenceRequest
import za.org.ecdoe.elevate.dto.UpdateProfileRequest
import za.org.ecdoe.elevate.dto.UpdateSignupModeRequest
import za.org.ecdoe.elevate.dto.UpdateStatusRequest
import za.org.ecdoe.elevate.dto.UpdateVerificationRequest
import za.org.ecdoe.elevate.dto.UserDetailResponse
import za.org.ecdoe.elevate.dto.UserDirectoryPageResponse
import za.org.ecdoe.elevate.learning.AwardRecord
import za.org.ecdoe.elevate.learning.CptdCycleSummary
import za.org.ecdoe.elevate.learning.CredentialVerificationResponse
import za.org.ecdoe.elevate.learning.Enrollment
import za.org.ecdoe.elevate.learning.EvidenceSubmission
import za.org.ecdoe.elevate.learning.Programme
import za.org.ecdoe.elevate.learning.WorkshopSession
import za.org.ecdoe.elevate.reporting.DistrictComplianceReport
import za.org.ecdoe.elevate.serialization.Codec
import za.org.ecdoe.elevate.value.UserId

class ApiFailure(
    val statusCode: Int,
    override val message: String,
    val requestId: String? = null,
) : Exception(message)

/**
 * Multiplatform Ktor HTTP client connecting Compose screens to the Elevate Ktor server.
 */
class ElevateApiClient(
    private val baseUrl: String = "http://localhost:8080",
) {
    private var bearerToken: String? = null

    private val client = HttpClient {
        install(ContentNegotiation) {
            json(Codec.jsonCodec)
        }
    }

    fun setToken(token: String?) {
        bearerToken = token
    }

    private suspend inline fun <reified T> unwrap(response: HttpResponse): T {
        if (response.status.isSuccess()) return response.body()
        val raw = runCatching { response.bodyAsText() }.getOrDefault("")
        val parsed = runCatching { Codec.jsonCodec.decodeFromString<ApiErrorResponse>(raw) }.getOrNull()
        throw ApiFailure(
            statusCode = response.status.value,
            message = parsed?.message ?: "Request failed (${response.status.value})",
            requestId = parsed?.request_id ?: response.headers["X-Request-Id"],
        )
    }

    private fun io.ktor.client.request.HttpRequestBuilder.authHeader() {
        bearerToken?.let { header(HttpHeaders.Authorization, "Bearer $it") }
    }

    suspend fun getSignupMode(): SignupSettingsResponse =
        unwrap(client.get("$baseUrl/authn/signup-mode"))

    suspend fun signIn(username: String, password: String): AuthResponse =
        unwrap(
            client.post("$baseUrl/authn/signin") {
                contentType(ContentType.Application.Json)
                setBody(LoginRequest(username, password))
            },
        )

    suspend fun signUp(request: SignupRequest): UserAggregate =
        unwrap(
            client.post("$baseUrl/authn/signup") {
                contentType(ContentType.Application.Json)
                setBody(request)
            },
        )

    suspend fun requestPasswordReset(email: String): MessageResponse =
        unwrap(
            client.post("$baseUrl/authn/password-reset/request") {
                contentType(ContentType.Application.Json)
                setBody(PasswordResetRequestDto(email))
            },
        )

    suspend fun confirmPasswordReset(email: String, token: String, newPassword: String): MessageResponse =
        unwrap(
            client.post("$baseUrl/authn/password-reset/confirm") {
                contentType(ContentType.Application.Json)
                setBody(PasswordResetConfirmDto(email, token, newPassword))
            },
        )

    suspend fun changePassword(currentPassword: String, newPassword: String): MessageResponse =
        unwrap(
            client.post("$baseUrl/authn/change-password") {
                authHeader()
                contentType(ContentType.Application.Json)
                setBody(ChangePasswordRequest(currentPassword, newPassword))
            },
        )

    suspend fun signOutAll(): MessageResponse =
        unwrap(client.post("$baseUrl/authn/signout-all") { authHeader() })

    suspend fun getMyUser(): UserDetailResponse =
        unwrap(client.get("$baseUrl/api/v1/user/my-user") { authHeader() })

    suspend fun getDirectory(query: String? = null): UserDirectoryPageResponse =
        unwrap(
            client.get("$baseUrl/api/v1/user/directory") {
                authHeader()
                if (!query.isNullOrBlank()) parameter("q", query)
            },
        )

    suspend fun getUser(id: UserId): UserDetailResponse =
        unwrap(client.get("$baseUrl/api/v1/user/$id") { authHeader() })

    suspend fun updateProfile(id: UserId, request: UpdateProfileRequest): UserAggregate =
        unwrap(
            client.put("$baseUrl/api/v1/user/$id/profile") {
                authHeader()
                contentType(ContentType.Application.Json)
                setBody(request)
            },
        )

    suspend fun updateStatus(id: UserId, request: UpdateStatusRequest): MessageResponse =
        unwrap(
            client.put("$baseUrl/api/v1/user/$id/status") {
                authHeader()
                contentType(ContentType.Application.Json)
                setBody(request)
            },
        )

    suspend fun awardCertificate(id: UserId, code: String, reason: String? = null) {
        unwrap<Unit>(
            client.post("$baseUrl/api/v1/user/$id/portfolio/certificates") {
                authHeader()
                contentType(ContentType.Application.Json)
                setBody(PortfolioActionRequest(code, reason))
            },
        )
    }

    suspend fun listProgrammes(): List<Programme> =
        unwrap(client.get("$baseUrl/api/v1/programmes") { authHeader() })

    suspend fun listSessions(district: String? = null): List<WorkshopSession> =
        unwrap(
            client.get("$baseUrl/api/v1/sessions") {
                authHeader()
                if (!district.isNullOrBlank()) parameter("district", district)
            },
        )

    suspend fun enroll(sessionId: String): Enrollment =
        unwrap(client.post("$baseUrl/api/v1/sessions/$sessionId/enroll") { authHeader() })

    suspend fun checkIn(sessionId: String, code: String, clientRequestId: String? = null): Enrollment =
        unwrap(
            client.post("$baseUrl/api/v1/sessions/$sessionId/checkin") {
                authHeader()
                contentType(ContentType.Application.Json)
                setBody(AttendanceCheckInRequest(code, clientRequestId))
            },
        )

    suspend fun submitEvidence(request: SubmitEvidenceRequest): EvidenceSubmission =
        unwrap(
            client.post("$baseUrl/api/v1/evidence") {
                authHeader()
                contentType(ContentType.Application.Json)
                setBody(request)
            },
        )

    suspend fun listPendingEvidence(): List<EvidenceSubmission> =
        unwrap(client.get("$baseUrl/api/v1/evidence") { authHeader() })

    suspend fun reviewEvidence(evidenceId: String, request: ReviewEvidenceRequest) {
        unwrap<Unit>(
            client.post("$baseUrl/api/v1/evidence/$evidenceId/review") {
                authHeader()
                contentType(ContentType.Application.Json)
                setBody(request)
            },
        )
    }

    suspend fun getAwards(userId: UserId): List<AwardRecord> =
        unwrap(client.get("$baseUrl/api/v1/users/$userId/awards") { authHeader() })

    suspend fun getCptdSummary(userId: UserId): CptdCycleSummary =
        unwrap(client.get("$baseUrl/api/v1/users/$userId/cptd") { authHeader() })

    suspend fun verifyCredential(code: String): CredentialVerificationResponse =
        unwrap(client.get("$baseUrl/api/v1/verify/$code"))

    suspend fun getComplianceReport(district: String? = null): DistrictComplianceReport =
        unwrap(
            client.get("$baseUrl/api/v1/reports/compliance") {
                authHeader()
                if (!district.isNullOrBlank()) parameter("district", district)
            },
        )

    suspend fun exportComplianceCsv(district: String? = null): String {
        val response = client.get("$baseUrl/api/v1/reports/export.csv") {
            authHeader()
            if (!district.isNullOrBlank()) parameter("district", district)
        }
        return if (response.status.isSuccess()) response.bodyAsText()
        else throw ApiFailure(response.status.value, "Unable to export CSV", response.headers["X-Request-Id"])
    }

    suspend fun listInvites(): List<InviteSummaryDto> =
        unwrap(client.get("$baseUrl/api/v1/admin/invites") { authHeader() })

    suspend fun createInvite(request: CreateInviteRequest): InviteSummaryDto =
        unwrap(
            client.post("$baseUrl/api/v1/admin/invites") {
                authHeader()
                contentType(ContentType.Application.Json)
                setBody(request)
            },
        )

    suspend fun revokeInvite(inviteId: String): MessageResponse =
        unwrap(client.post("$baseUrl/api/v1/admin/invites/$inviteId/revoke") { authHeader() })

    suspend fun updateSignupMode(request: UpdateSignupModeRequest): SignupSettingsResponse =
        unwrap(
            client.put("$baseUrl/api/v1/admin/settings/signup-mode") {
                authHeader()
                contentType(ContentType.Application.Json)
                setBody(request)
            },
        )

    suspend fun assignRole(userId: UserId, request: AssignRoleRequest): MessageResponse =
        unwrap(
            client.post("$baseUrl/api/v1/admin/users/$userId/roles") {
                authHeader()
                contentType(ContentType.Application.Json)
                setBody(request)
            },
        )

    suspend fun reviewVerification(userId: UserId, request: UpdateVerificationRequest): MessageResponse =
        unwrap(
            client.put("$baseUrl/api/v1/admin/users/$userId/verification") {
                authHeader()
                contentType(ContentType.Application.Json)
                setBody(request)
            },
        )

    suspend fun listAuditLogs(): List<AuditLogEntry> =
        unwrap(client.get("$baseUrl/api/v1/admin/audit") { authHeader() })

    suspend fun syncOfflineBatch(items: List<OfflineSyncItem>): OfflineSyncBatchResponse =
        unwrap(
            client.post("$baseUrl/api/v1/sync/offline") {
                authHeader()
                contentType(ContentType.Application.Json)
                setBody(items)
            },
        )

    fun close() {
        client.close()
    }
}
