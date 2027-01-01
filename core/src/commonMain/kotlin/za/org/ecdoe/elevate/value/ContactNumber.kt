package za.org.ecdoe.elevate.value

import kotlinx.serialization.Serializable
import kotlin.jvm.JvmInline

@JvmInline
@Serializable
value class ContactNumber(val value: String) {
    init {
        require(value.matches(Regex(TELEPHONE_NUMBER_REGEX_PATTERN))) { "Invalid contact number format" }
    }

    override fun toString(): String = value

    companion object {
        const val TELEPHONE_NUMBER_REGEX_PATTERN = "^\\+?[0-9]{10,15}$"
    }
}

val String.tel: ContactNumber
    get() = ContactNumber(this)

typealias Contact = ContactNumber
