package za.org.ecdoe.elevate

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Represents the professional role or classification of a user within the Elevate system.
 *
 * This sealed class hierarchy categorizes personnel (e.g., educators, officials, general staff)
 * and supports polymorphic serialization via kotlinx.serialization.
 *
 * Example:
 * ```kotlin
 * val educator = Designation.Educator.DOE
 * val parsed = Designation.of("educator:sgb") // Returns Designation.Educator.SGB
 * ```
 */
@Serializable
sealed class Designation {
    /**
     * The raw string identifier for the designation, used for storage and serialization.
     */
    abstract val value: String

    /**
     * Represents an unknown or explicitly undefined designation.
     */
    @Serializable
    @SerialName("unspecified")
    data object Unspecified : Designation() {
        override val value: String = "unspecified"
    }

    /**
     * Represents a general staff member or user without a specialized educator or official designation.
     */
    @Serializable
    @SerialName("general")
    data object General : Designation() {
        override val value: String = "general"
    }

    /**
     * Base class for teaching staff, subdivided by their employing authority.
     *
     * @property value The serialized string identifier for the educator type.
     */
    @Serializable
    @SerialName("educator")
    sealed class Educator(override val value: String) : Designation() {

        /**
         * An educator employed by a School Governing Body (SGB).
         */
        @Serializable
        @SerialName("educator:sgb")
        data object SGB : Educator("educator:sgb")

        /**
         * An educator employed by the Department of Education (DoE).
         */
        @Serializable
        @SerialName("educator:doe")
        data object DOE : Educator("educator:doe")
    }

    /**
     * Represents an official employed directly by the Department of Education.
     */
    @Serializable
    @SerialName("official")
    data object Official : Designation() {
        override val value: String = "official"
    }

    companion object {
        /**
         * Maps a raw string label to its corresponding [Designation] instance.
         *
         * Defaults to [Unspecified] if the label is not recognized.
         *
         * Example:
         * ```kotlin
         * val designation = Designation.of("official") // Designation.Official
         * val fallback = Designation.of("unknown_role") // Designation.Unspecified
         * ```
         *
         * @param label The string value to parse.
         * @return The matching [Designation] instance.
         */
        fun of(label: String): Designation {
            return when (label) {
                Official.value -> Official
                Educator.DOE.value -> Educator.DOE
                Educator.SGB.value -> Educator.SGB
                General.value -> General
                else -> Unspecified
            }
        }
    }

    /**
     * Formats this designation as a printable string description.
     */
    fun print() = "Designation($value)"

    override fun toString(): String = value
}
