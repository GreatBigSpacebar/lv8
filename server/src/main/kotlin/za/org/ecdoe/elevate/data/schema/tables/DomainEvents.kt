package za.org.ecdoe.elevate.data.schema.tables

import org.jetbrains.exposed.v1.core.dao.id.UuidTable
import kotlin.time.Clock
import kotlin.uuid.ExperimentalUuidApi

@OptIn(ExperimentalUuidApi::class)
object DomainEvents : UuidTable("domain_events") {
    val event_type = varchar("event_type", 64)
    val user_id = uuid("user_id")
    val ts_occurred = long("ts_occurred").clientDefault { Clock.System.now().epochSeconds }
    val summary = varchar("summary", 255)
    val detail = varchar("detail", 255).nullable().default(null)
}
