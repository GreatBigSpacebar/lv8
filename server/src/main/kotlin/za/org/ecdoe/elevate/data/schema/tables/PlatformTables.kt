package za.org.ecdoe.elevate.data.schema.tables

import org.jetbrains.exposed.v1.core.ReferenceOption
import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.core.dao.id.UuidTable
import kotlin.uuid.ExperimentalUuidApi

object GrantsTable : Table("grants") {
    val grant_key = varchar("grant_key", 64)
    val description = varchar("description", 255)
    override val primaryKey = PrimaryKey(grant_key)
}

object RolesTable : Table("roles") {
    val role_key = varchar("role_key", 40)
    val label = varchar("label", 80)
    override val primaryKey = PrimaryKey(role_key)
}

object RoleGrantsTable : Table("role_grants") {
    val role_key = varchar("role_key", 40).references(RolesTable.role_key, onDelete = ReferenceOption.CASCADE)
    val grant_key = varchar("grant_key", 64).references(GrantsTable.grant_key, onDelete = ReferenceOption.CASCADE)
    override val primaryKey = PrimaryKey(role_key, grant_key)
}

@OptIn(ExperimentalUuidApi::class)
object UserRolesTable : UuidTable("user_roles") {
    val user_id = uuid("user_id").references(UserAccounts.id, onDelete = ReferenceOption.CASCADE)
    val role_key = varchar("role_key", 40).references(RolesTable.role_key, onDelete = ReferenceOption.CASCADE)
    val scope = varchar("scope", 120)
    val granted_by = uuid("granted_by").nullable()
    val granted_at = long("granted_at")
}

@OptIn(ExperimentalUuidApi::class)
object UserGrantsTable : UuidTable("user_grants") {
    val user_id = uuid("user_id").references(UserAccounts.id, onDelete = ReferenceOption.CASCADE)
    val grant_key = varchar("grant_key", 64).references(GrantsTable.grant_key, onDelete = ReferenceOption.CASCADE)
    val scope = varchar("scope", 120)
    val granted_by = uuid("granted_by").nullable()
    val granted_at = long("granted_at")
}

@OptIn(ExperimentalUuidApi::class)
object AuditLogsTable : UuidTable("audit_logs") {
    val actor_user_id = uuid("actor_user_id").nullable()
    val action = varchar("action", 80)
    val target_type = varchar("target_type", 40)
    val target_id = varchar("target_id", 120)
    val reason = varchar("reason", 255).nullable()
    val request_id = varchar("request_id", 64).nullable()
    val detail = varchar("detail", 512).nullable()
    val ts_occurred = long("ts_occurred")
}

object AppSettingsTable : Table("app_settings") {
    val setting_key = varchar("setting_key", 64)
    val setting_value = varchar("setting_value", 255)
    val updated_by = uuid("updated_by").nullable()
    val updated_at = long("updated_at")
    override val primaryKey = PrimaryKey(setting_key)
}

@OptIn(ExperimentalUuidApi::class)
object InviteTokensTable : UuidTable("invite_tokens") {
    val email_normalized = varchar("email_normalized", 254)
    val token_hash = varchar("token_hash", 128).uniqueIndex()
    val email_delivery_status = varchar("email_delivery_status", 24)
    val created_by = uuid("created_by")
    val created_at = long("created_at")
    val expires_at = long("expires_at")
    val used_at = long("used_at").nullable()
    val used_by_user_id = uuid("used_by_user_id").nullable()
    val revoked_at = long("revoked_at").nullable()
    val revoked_by = uuid("revoked_by").nullable()
}

@OptIn(ExperimentalUuidApi::class)
object AccountActionTokensTable : UuidTable("account_action_tokens") {
    val user_id = uuid("user_id").references(UserAccounts.id, onDelete = ReferenceOption.CASCADE)
    val email_normalized = varchar("email_normalized", 254)
    val purpose = varchar("purpose", 32)
    val token_hash = varchar("token_hash", 128).uniqueIndex()
    val created_at = long("created_at")
    val expires_at = long("expires_at")
    val used_at = long("used_at").nullable()
}

@OptIn(ExperimentalUuidApi::class)
object AwardRecordsTable : UuidTable("award_records") {
    val user_id = uuid("user_id")
    val kind = varchar("kind", 24)
    val code = varchar("code", 64)
    val title = varchar("title", 160)
    val points = integer("points").default(0)
    val activity_type = varchar("activity_type", 40).nullable()
    val awarder_user_id = uuid("awarder_user_id").nullable()
    val status = varchar("status", 24).default("Active")
    val issued_at = long("issued_at")
    val revoked_at = long("revoked_at").nullable()
    val revocation_reason = varchar("revocation_reason", 255).nullable()
    val verification_code = varchar("verification_code", 64).uniqueIndex()
    val source_enrollment_id = uuid("source_enrollment_id").nullable()
    val anonymised_at = long("anonymised_at").nullable()
}

@OptIn(ExperimentalUuidApi::class)
object ProgrammesTable : UuidTable("programmes") {
    val code = varchar("code", 40).uniqueIndex()
    val title = varchar("title", 160)
    val description = text("description")
    val certificate_code = varchar("certificate_code", 40)
    val badge_name = varchar("badge_name", 80).nullable()
    val activity_type = varchar("activity_type", 40)
    val cptd_points = integer("cptd_points")
    val duration_days = integer("duration_days").default(1)
    val sace_endorsed = bool("sace_endorsed").default(false)
    val requires_evidence = bool("requires_evidence").default(true)
    val district_code = varchar("district_code", 16).nullable()
}

@OptIn(ExperimentalUuidApi::class)
object WorkshopSessionsTable : UuidTable("workshop_sessions") {
    val programme_id = uuid("programme_id").references(ProgrammesTable.id, onDelete = ReferenceOption.CASCADE)
    val title = varchar("title", 160)
    val district_code = varchar("district_code", 16)
    val cmc_code = varchar("cmc_code", 24).nullable()
    val facilitator_user_id = uuid("facilitator_user_id")
    val starts_at = long("starts_at")
    val ends_at = long("ends_at")
    val check_in_code = varchar("check_in_code", 24)
    val max_participants = integer("max_participants").default(60)
}

@OptIn(ExperimentalUuidApi::class)
object EnrollmentsTable : UuidTable("enrollments") {
    val session_id = uuid("session_id").references(WorkshopSessionsTable.id, onDelete = ReferenceOption.CASCADE)
    val programme_id = uuid("programme_id").references(ProgrammesTable.id, onDelete = ReferenceOption.CASCADE)
    val user_id = uuid("user_id")
    val status = varchar("status", 24).default("Enrolled")
    val attended_at = long("attended_at").nullable()
    val created_at = long("created_at")
}

@OptIn(ExperimentalUuidApi::class)
object EvidenceSubmissionsTable : UuidTable("evidence_submissions") {
    val enrollment_id = uuid("enrollment_id").references(EnrollmentsTable.id, onDelete = ReferenceOption.CASCADE)
    val user_id = uuid("user_id")
    val title = varchar("title", 160)
    val reflection = text("reflection")
    val file_name = varchar("file_name", 255).nullable()
    val mime_type = varchar("mime_type", 120).nullable()
    val file_size_bytes = long("file_size_bytes").nullable()
    val status = varchar("status", 24).default("Pending")
    val reviewer_user_id = uuid("reviewer_user_id").nullable()
    val review_note = varchar("review_note", 512).nullable()
    val submitted_at = long("submitted_at")
    val reviewed_at = long("reviewed_at").nullable()
}

object IdempotencyKeysTable : Table("idempotency_keys") {
    val client_request_id = varchar("client_request_id", 128)
    val actor_user_id = uuid("actor_user_id")
    val kind = varchar("kind", 32)
    val processed_at = long("processed_at")
    override val primaryKey = PrimaryKey(client_request_id)
}
