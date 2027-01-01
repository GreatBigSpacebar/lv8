package za.org.ecdoe.elevate.value

import kotlinx.serialization.Serializable
import kotlin.jvm.JvmInline
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

@Serializable
@JvmInline
value class UserId @OptIn(ExperimentalUuidApi::class) constructor(val value: Uuid = Uuid.generateV7()) {
    init {
        require(value.toString().isNotBlank()) { "UserId cannot be blank" }
    }

    override fun toString(): String = value.toHexDashString()

    companion object {
        @OptIn(ExperimentalUuidApi::class)
        fun fromString(uuidString: String) = UserId(Uuid.parse(uuidString))
    }
}

@OptIn(ExperimentalUuidApi::class)
val String.uid
    get() = UserId(Uuid.parse(this))
