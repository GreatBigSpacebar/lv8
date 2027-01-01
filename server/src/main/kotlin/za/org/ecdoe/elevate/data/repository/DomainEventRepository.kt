package za.org.ecdoe.elevate.data.repository

import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import za.org.ecdoe.elevate.data.schema.tables.DomainEvents
import za.org.ecdoe.elevate.rx.DomainEventRecord
import za.org.ecdoe.elevate.value.UserId
import kotlin.time.Clock
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

interface DomainEventRepository {
    suspend fun append(type: String, userId: UserId, summary: String, detail: String? = null)
    suspend fun listRecent(limit: Int = 50, typeFilter: String? = null): List<DomainEventRecord>
}

class ExposedDomainEventRepository(private val db: Database) : DomainEventRepository {
    @OptIn(ExperimentalUuidApi::class)
    override suspend fun append(type: String, userId: UserId, summary: String, detail: String?): Unit =
        transaction(db) {
            DomainEvents.insert {
                it[DomainEvents.id] = Uuid.generateV7()
                it[DomainEvents.event_type] = type
                it[DomainEvents.user_id] = userId.value
                it[DomainEvents.ts_occurred] = Clock.System.now().epochSeconds
                it[DomainEvents.summary] = summary.take(255)
                it[DomainEvents.detail] = detail?.take(255)
            }
        }

    override suspend fun listRecent(limit: Int, typeFilter: String?): List<DomainEventRecord> =
        transaction(db) {
            val query = DomainEvents.selectAll().let {
                if (!typeFilter.isNullOrBlank()) it.where { DomainEvents.event_type eq typeFilter } else it
            }
            query.orderBy(DomainEvents.ts_occurred, SortOrder.DESC)
                .limit(limit.coerceIn(1, 200))
                .map {
                    DomainEventRecord(
                        id = it[DomainEvents.id].value.toString(),
                        type = it[DomainEvents.event_type],
                        userId = it[DomainEvents.user_id].toString(),
                        timestamp = it[DomainEvents.ts_occurred],
                        summary = it[DomainEvents.summary],
                        detail = it[DomainEvents.detail],
                    )
                }
        }
}
