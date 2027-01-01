package za.org.ecdoe.elevate.api.routing

import io.ktor.http.ContentDisposition
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.auth.authenticate
import io.ktor.server.request.receive
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.response.respondBytes
import io.ktor.server.response.respondText
import io.ktor.server.routing.Routing
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.put
import io.ktor.server.routing.route
import kotlinx.serialization.Serializable
import org.koin.ktor.ext.get
import za.org.ecdoe.elevate.api.API_VERSION
import za.org.ecdoe.elevate.api.requestId
import za.org.ecdoe.elevate.api.routing.authn.requireActorId
import za.org.ecdoe.elevate.auth.RoleKey
import za.org.ecdoe.elevate.learning.EvidenceSubmission
import za.org.ecdoe.elevate.dto.ApiErrorResponse
import za.org.ecdoe.elevate.dto.AssignGrantRequest
import za.org.ecdoe.elevate.dto.AssignRoleRequest
import za.org.ecdoe.elevate.dto.AttendanceCheckInRequest
import za.org.ecdoe.elevate.dto.CreateInviteRequest
import za.org.ecdoe.elevate.dto.CreateProgrammeRequest
import za.org.ecdoe.elevate.dto.CreateSessionRequest
import za.org.ecdoe.elevate.dto.MessageResponse
import za.org.ecdoe.elevate.dto.OfflineSyncBatchResponse
import za.org.ecdoe.elevate.dto.OfflineSyncItem
import za.org.ecdoe.elevate.dto.ReviewEvidenceRequest
import za.org.ecdoe.elevate.dto.SignupSettingsResponse
import za.org.ecdoe.elevate.dto.SubmitEvidenceRequest
import za.org.ecdoe.elevate.dto.UpdateSignupModeRequest
import za.org.ecdoe.elevate.dto.UpdateVerificationRequest
import za.org.ecdoe.elevate.services.AuthorizationService
import za.org.ecdoe.elevate.services.InviteAndSettingsService
import za.org.ecdoe.elevate.services.LearningService
import za.org.ecdoe.elevate.services.ReportingService
import za.org.ecdoe.elevate.services.UserService
import za.org.ecdoe.elevate.value.EcdoeGeography
import za.org.ecdoe.elevate.value.uid

fun Routing.platformRouting() {
    route("/api/v$API_VERSION") {
        // Public minimal QR credential verification reflecting active vs revoked status
        get("/verify/{code}") {
            val code = call.parameters["code"]
                ?: return@get call.respond(HttpStatusCode.BadRequest, ApiErrorResponse("BadRequest", "Missing verification code"))
            val result = get<LearningService>().verifyCredential(code)
                ?: return@get call.respond(
                    HttpStatusCode.NotFound,
                    ApiErrorResponse("NotFound", "No credential matches verification code '$code'."),
                )
            call.respond(HttpStatusCode.OK, result)
        }

        // Geography catalogs
        get("/geography/circuits") {
            val district = call.request.queryParameters["district"]
            val list = if (district.isNullOrBlank()) EcdoeGeography.circuits else EcdoeGeography.circuitsInDistrict(district)
            call.respond(HttpStatusCode.OK, list)
        }

        get("/geography/schools") {
            val cmc = call.request.queryParameters["cmc"]
            val q = call.request.queryParameters["q"]?.trim()?.lowercase()
            val list = EcdoeGeography.schools.filter { school ->
                (cmc.isNullOrBlank() || school.cmcCode.equals(cmc, ignoreCase = true)) &&
                    (q.isNullOrBlank() || school.name.lowercase().contains(q) || school.emisNumber.contains(q))
            }
            call.respond(HttpStatusCode.OK, list)
        }

        authenticate("auth-jwt") {
            // Admin: settings, invites, roles, grants, verification, audit log
            route("/admin") {
                get("/settings/signup-mode") {
                    val mode = get<InviteAndSettingsService>().getSignupMode()
                    call.respond(HttpStatusCode.OK, SignupSettingsResponse(mode))
                }

                put("/settings/signup-mode") {
                    val actor = call.requireActorId()
                    val req = call.receive<UpdateSignupModeRequest>()
                    val mode = get<InviteAndSettingsService>().updateSignupMode(
                        actor = actor,
                        mode = req.signup_mode,
                        reason = req.reason,
                        requestId = call.requestId(),
                    )
                    call.respond(HttpStatusCode.OK, SignupSettingsResponse(mode))
                }

                get("/invites") {
                    val actor = call.requireActorId()
                    call.respond(HttpStatusCode.OK, get<InviteAndSettingsService>().listInvites(actor))
                }

                post("/invites") {
                    val actor = call.requireActorId()
                    val req = call.receive<CreateInviteRequest>()
                    val created = get<InviteAndSettingsService>().createInvite(actor, req, call.requestId())
                    call.respond(HttpStatusCode.Created, created)
                }

                post("/invites/{id}/resend") {
                    val actor = call.requireActorId()
                    val inviteId = call.parameters["id"]
                        ?: return@post call.respond(HttpStatusCode.BadRequest, ApiErrorResponse("BadRequest", "Missing invite ID"))
                    val reissued = get<InviteAndSettingsService>().resendInvite(actor, inviteId, call.requestId())
                    call.respond(HttpStatusCode.OK, reissued)
                }

                post("/invites/{id}/revoke") {
                    val actor = call.requireActorId()
                    val inviteId = call.parameters["id"]
                        ?: return@post call.respond(HttpStatusCode.BadRequest, ApiErrorResponse("BadRequest", "Missing invite ID"))
                    get<InviteAndSettingsService>().revokeInvite(actor, inviteId, requestId = call.requestId())
                    call.respond(HttpStatusCode.OK, MessageResponse("Invitation revoked."))
                }

                post("/users/{id}/roles") {
                    val actor = call.requireActorId()
                    val targetId = call.parameters["id"]?.uid
                        ?: return@post call.respond(HttpStatusCode.BadRequest, ApiErrorResponse("BadRequest", "Invalid user ID"))
                    val req = call.receive<AssignRoleRequest>()
                    get<AuthorizationService>().assignRole(actor, targetId, req, call.requestId())
                    call.respond(HttpStatusCode.OK, MessageResponse("Role '${req.role_key.key}' assigned."))
                }

                delete("/users/{id}/roles/{roleKey}") {
                    val actor = call.requireActorId()
                    val targetId = call.parameters["id"]?.uid
                        ?: return@delete call.respond(HttpStatusCode.BadRequest, ApiErrorResponse("BadRequest", "Invalid user ID"))
                    val rawKey = call.parameters["roleKey"]
                        ?: return@delete call.respond(HttpStatusCode.BadRequest, ApiErrorResponse("BadRequest", "Missing role key"))
                    val scope = call.request.queryParameters["scope"] ?: "province"
                    val roleKey = RoleKey.entries.firstOrNull {
                        it.key.equals(rawKey, ignoreCase = true) || it.name.equals(rawKey, ignoreCase = true)
                    } ?: throw IllegalArgumentException("Unknown role key: $rawKey")
                    get<AuthorizationService>().revokeRole(actor, targetId, roleKey, scope, requestId = call.requestId())
                    call.respond(HttpStatusCode.OK, MessageResponse("Role '${roleKey.key}' revoked."))
                }

                post("/users/{id}/grants") {
                    val actor = call.requireActorId()
                    val targetId = call.parameters["id"]?.uid
                        ?: return@post call.respond(HttpStatusCode.BadRequest, ApiErrorResponse("BadRequest", "Invalid user ID"))
                    val req = call.receive<AssignGrantRequest>()
                    get<AuthorizationService>().assignDirectGrant(actor, targetId, req, call.requestId())
                    call.respond(HttpStatusCode.OK, MessageResponse("Grant '${req.grant.key}' assigned."))
                }

                put("/users/{id}/verification") {
                    val actor = call.requireActorId()
                    val targetId = call.parameters["id"]?.uid
                        ?: return@put call.respond(HttpStatusCode.BadRequest, ApiErrorResponse("BadRequest", "Invalid user ID"))
                    val req = call.receive<UpdateVerificationRequest>()
                    get<UserService>().reviewIdentifierVerification(actor, targetId, req.field, req.status, req.reason)
                    call.respond(HttpStatusCode.OK, MessageResponse("${req.field.uppercase()} verification set to ${req.status}."))
                }

                get("/audit") {
                    val actor = call.requireActorId()
                    val limit = call.request.queryParameters["limit"]?.toIntOrNull() ?: 100
                    val action = call.request.queryParameters["action"]
                    call.respond(HttpStatusCode.OK, get<AuthorizationService>().listAuditLogs(actor, limit, action))
                }
            }

            // Phase 4: Learning & evidence loop
            get("/programmes") {
                val district = call.request.queryParameters["district"]
                call.respond(HttpStatusCode.OK, get<LearningService>().listProgrammes(district))
            }

            post("/programmes") {
                val actor = call.requireActorId()
                val req = call.receive<CreateProgrammeRequest>()
                call.respond(HttpStatusCode.Created, get<LearningService>().createProgramme(actor, req))
            }

            get("/sessions") {
                val district = call.request.queryParameters["district"]
                call.respond(HttpStatusCode.OK, get<LearningService>().listSessions(district))
            }

            post("/sessions") {
                val actor = call.requireActorId()
                val req = call.receive<CreateSessionRequest>()
                call.respond(HttpStatusCode.Created, get<LearningService>().createSession(actor, req))
            }

            post("/sessions/{id}/enroll") {
                val actor = call.requireActorId()
                val sessionId = call.parameters["id"]
                    ?: return@post call.respond(HttpStatusCode.BadRequest, ApiErrorResponse("BadRequest", "Missing session ID"))
                call.respond(HttpStatusCode.Created, get<LearningService>().enroll(actor, sessionId))
            }

            post("/sessions/{id}/checkin") {
                val actor = call.requireActorId()
                val sessionId = call.parameters["id"]
                    ?: return@post call.respond(HttpStatusCode.BadRequest, ApiErrorResponse("BadRequest", "Missing session ID"))
                val req = call.receive<AttendanceCheckInRequest>()
                val (enrollment, _) = get<LearningService>().checkInAttendance(
                    actor = actor,
                    sessionId = sessionId,
                    checkInCode = req.check_in_code,
                    clientRequestId = req.client_request_id,
                )
                call.respond(HttpStatusCode.OK, enrollment)
            }

            get("/evidence") {
                val actor = call.requireActorId()
                call.respond(HttpStatusCode.OK, get<LearningService>().listEvidenceForReviewer(actor))
            }

            post("/evidence") {
                val actor = call.requireActorId()
                val req = call.receive<SubmitEvidenceRequest>()
                val (submission, _) = get<LearningService>().submitEvidence(actor, req)
                call.respond(HttpStatusCode.Created, submission)
            }

            post("/evidence/{id}/review") {
                val actor = call.requireActorId()
                val evidenceId = call.parameters["id"]
                    ?: return@post call.respond(HttpStatusCode.BadRequest, ApiErrorResponse("BadRequest", "Missing evidence ID"))
                val req = call.receive<ReviewEvidenceRequest>()
                val (updated, award) = get<LearningService>().reviewEvidence(actor, evidenceId, req)
                call.respond(
                    HttpStatusCode.OK,
                    ReviewEvidenceResponse(
                        evidence = updated,
                        awarded_credential_code = award?.code,
                    ),
                )
            }

            get("/users/{id}/awards") {
                val userId = call.parameters["id"]?.uid
                    ?: return@get call.respond(HttpStatusCode.BadRequest, ApiErrorResponse("BadRequest", "Invalid user ID"))
                call.respond(HttpStatusCode.OK, get<LearningService>().getAwardsForUser(userId))
            }

            get("/users/{id}/cptd") {
                val userId = call.parameters["id"]?.uid
                    ?: return@get call.respond(HttpStatusCode.BadRequest, ApiErrorResponse("BadRequest", "Invalid user ID"))
                call.respond(HttpStatusCode.OK, get<LearningService>().getCptdCycleSummary(userId))
            }

            post("/awards/{id}/revoke") {
                val actor = call.requireActorId()
                val awardId = call.parameters["id"]
                    ?: return@post call.respond(HttpStatusCode.BadRequest, ApiErrorResponse("BadRequest", "Missing award ID"))
                val body = runCatching { call.receive<Map<String, String>>() }.getOrDefault(emptyMap())
                call.respond(HttpStatusCode.OK, get<LearningService>().revokeAward(actor, awardId, body["reason"]))
            }

            // Phase 5: District compliance reporting & audited exports
            get("/reports/compliance") {
                val actor = call.requireActorId()
                val district = call.request.queryParameters["district"]?.takeIf { it.isNotBlank() }
                call.respond(HttpStatusCode.OK, get<ReportingService>().buildComplianceReport(actor, district))
            }

            get("/reports/export.csv") {
                val actor = call.requireActorId()
                val district = call.request.queryParameters["district"]?.takeIf { it.isNotBlank() }
                val csv = get<ReportingService>().exportCsv(actor, district)
                call.response.header(
                    HttpHeaders.ContentDisposition,
                    ContentDisposition.Attachment.withParameter(
                        ContentDisposition.Parameters.FileName,
                        "elevate-compliance-${district ?: "province"}.csv",
                    ).toString(),
                )
                call.respondText(csv, ContentType.Text.CSV)
            }

            get("/reports/export.pdf") {
                val actor = call.requireActorId()
                val district = call.request.queryParameters["district"]?.takeIf { it.isNotBlank() }
                val pdfBytes = get<ReportingService>().exportCompactPdf(actor, district)
                call.response.header(
                    HttpHeaders.ContentDisposition,
                    ContentDisposition.Attachment.withParameter(
                        ContentDisposition.Parameters.FileName,
                        "elevate-compliance-${district ?: "province"}.pdf",
                    ).toString(),
                )
                call.respondBytes(pdfBytes, ContentType.Application.Pdf)
            }

            // Phase 6: Offline idempotent sync endpoint
            post("/sync/offline") {
                val actor = call.requireActorId()
                val items = call.receive<List<OfflineSyncItem>>()
                val results = get<LearningService>().processOfflineBatch(actor, items)
                call.respond(HttpStatusCode.OK, OfflineSyncBatchResponse(results))
            }
        }
    }
}

@Serializable
data class ReviewEvidenceResponse(
    val evidence: EvidenceSubmission,
    val awarded_credential_code: String? = null,
)
