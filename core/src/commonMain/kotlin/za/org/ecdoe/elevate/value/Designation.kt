package za.org.ecdoe.elevate

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
sealed class Designation {
    abstract val value: String

    @Serializable
    @SerialName("unspecified")
    data object Unspecified : Designation() {
        override val value: String = "unspecified"
    }

    @Serializable
    @SerialName("general")
    data object General : Designation() {
        override val value: String = "general"
    }

    @Serializable
    @SerialName("educator")
    sealed class Educator(override val value: String) : Designation() {
        @Serializable
        @SerialName("educator:sgb")
        data object SGB : Educator("educator:sgb")

        @Serializable
        @SerialName("educator:doe")
        data object DOE : Educator("educator:doe")
    }

    @Serializable
    @SerialName("official")
    data object Official : Designation() {
        override val value: String = "official"
    }

    companion object {
        fun of(label: String): Designation = when (label) {
            Official.value -> Official
            Educator.DOE.value -> Educator.DOE
            Educator.SGB.value -> Educator.SGB
            General.value -> General
            else -> Unspecified
        }

        val all: List<Designation> = listOf(Official, Educator.DOE, Educator.SGB, General, Unspecified)
    }

    fun print() = "Designation($value)"
    override fun toString(): String = value
}
