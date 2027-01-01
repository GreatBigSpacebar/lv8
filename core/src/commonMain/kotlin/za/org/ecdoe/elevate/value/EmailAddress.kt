package za.org.ecdoe.elevate.value

import kotlinx.serialization.Serializable
import kotlin.jvm.JvmInline

@Serializable
@JvmInline
value class EmailAddress(val value: String) {
    init {
        require(value.isNotBlank() && value.length <= 254 && EMAIL_REGEX.matches(value)) {
            "Invalid email address format"
        }
    }

    fun normalized(): String = value.trim().lowercase()

    override fun toString(): String = value

    companion object {
        const val EMAIL_REGEX_PATTERN: String =
            "(?:[a-z0-9!#\$%&'*+/=?^_`{|}~-]+(?:\\.[a-z0-9!#\$%&'*+/=?^_`{|}~-]+)*|\"(?:[\\x01-\\x08\\x0b\\x0c\\x0e-\\x1f\\x21-\\x5b\\x5d-\\x7f]|\\\\[\\x01-\\x09\\x0b\\x0c\\x0e-\\x7f])*\")@(?:(?:[a-z0-9](?:[a-z0-9-]*[a-z0-9])?\\.)+[a-z0-9](?:[a-z0-9-]*[a-z0-9])?|\\[(?:(?:25[0-5]|2[0-4][0-9]|[01]?[0-9][0-9]?)\\.){3}(?:25[0-5]|2[0-4][0-9]|[01]?[0-9][0-9]?|[a-z0-9-]*[a-z0-9]:(?:[\\x01-\\x08\\x0b\\x0c\\x0e-\\x1f\\x21-\\x5a\\x53-\\x7f]|\\\\[\\x01-\\x09\\x0b\\x0c\\x0e-\\x7f])+)\\])"
        val EMAIL_REGEX: Regex = Regex(EMAIL_REGEX_PATTERN, RegexOption.IGNORE_CASE)
    }
}

val String.email: EmailAddress
    get() = EmailAddress(this)

typealias Email = EmailAddress
