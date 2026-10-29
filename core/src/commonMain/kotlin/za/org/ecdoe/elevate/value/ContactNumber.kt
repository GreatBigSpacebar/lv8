package za.org.ecdoe.elevate.value

import kotlinx.serialization.Serializable
import kotlin.jvm.JvmInline

/**
 * Represents a validated contact (telephone) number.
 *
 * Ensures that the provided string matches a valid telephone number format
 * (10–15 digits, optional '+' prefix) upon initialization.
 *
 * Example:
 * ```kotlin
 * val contact = ContactNumber("+27821234567")
 * val viaExtension = "0821234567".tel
 * ```
 *
 * @property value The raw string representation of the contact number.
 * @throws IllegalArgumentException If [value] does not match [TELEPHONE_NUMBER_REGEX_PATTERN].
 */
@JvmInline
@Serializable
value class ContactNumber(val value: String) {
    init {
        require(value.matches(Regex(TELEPHONE_NUMBER_REGEX_PATTERN))) { "Invalid contact number format" }
    }

    override fun toString(): String {
        return value
    }

    companion object {
        /** Regular expression for validating international telephone numbers (10–15 digits, optional '+' prefix). */
        const val TELEPHONE_NUMBER_REGEX_PATTERN = "^\\+?[0-9]{10,15}$"
    }
}

/**
 * Converts a [String] into a [ContactNumber].
 *
 * Example:
 * ```kotlin
 * val contact = "+27821234567".tel
 * ```
 *
 * @throws IllegalArgumentException If the string does not match the expected contact number format.
 */
val String.tel: ContactNumber
    get() = ContactNumber(this)

/** Type alias for [ContactNumber]. */
typealias Contact = ContactNumber
