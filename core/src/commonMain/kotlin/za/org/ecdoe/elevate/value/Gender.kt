package za.org.ecdoe.elevate.value

import kotlinx.serialization.Serializable

/**
 * Represents gender classification options for a user profile.
 *
 * Example:
 * ```kotlin
 * val gender = Gender.Female
 * ```
 */
@Serializable
enum class Gender {
    Male, Female, Other;
}