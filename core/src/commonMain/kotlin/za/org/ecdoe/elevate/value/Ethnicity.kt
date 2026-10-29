package za.org.ecdoe.elevate.value

import kotlinx.serialization.Serializable

/**
 * Represents demographic ethnicity categories aligned with South African Employment Equity standards.
 *
 * Example:
 * ```kotlin
 * val ethnicity = Ethnicity.African
 * ```
 */
@Serializable
enum class Ethnicity {
    /** African demographic category. */
    African,

    /** Indian demographic category. */
    Indian,

    /** Coloured demographic category. */
    Coloured,

    /** White demographic category. */
    White,

    /** Any other demographic category not explicitly listed. */
    Other;
}
