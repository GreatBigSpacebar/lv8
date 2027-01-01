package za.org.ecdoe.elevate.data.schema.tables

import org.jetbrains.exposed.v1.core.dao.id.UuidTable
import za.org.ecdoe.elevate.UserStatus
import kotlin.time.Clock
import kotlin.uuid.ExperimentalUuidApi

@OptIn(ExperimentalUuidApi::class)
object UserAccounts : UuidTable("user_accounts") {
    val email = varchar(Columns.EMAIL, 254).uniqueIndex()
    val username = varchar(Columns.USERNAME, 64).uniqueIndex()
    val hash = varchar(Columns.HASH, 255)
    val status = enumerationByName(Columns.STATUS, 24, UserStatus::class).default(UserStatus.Active)
    val ts_created = long(Columns.TS_CREATED).clientDefault { Clock.System.now().epochSeconds }
    val ts_updated = long(Columns.TS_UPDATED).clientDefault { Clock.System.now().epochSeconds }
    val update_password = bool(Columns.UPDATE_PASSWORD).default(false)
    val email_verified = bool(Columns.EMAIL_VERIFIED).default(false)
    val token_version = integer(Columns.TOKEN_VERSION).default(1)

    internal object Columns {
        const val ID = "id"
        const val EMAIL = "email"
        const val USERNAME = "username"
        const val HASH = "hash"
        const val STATUS = "status"
        const val TS_CREATED = "ts_created"
        const val TS_UPDATED = "ts_updated"
        const val UPDATE_PASSWORD = "update_password"
        const val EMAIL_VERIFIED = "email_verified"
        const val TOKEN_VERSION = "token_version"
    }
}
