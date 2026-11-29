package com.isaakhanimann.journal.data.substances.classes.roa

import com.isaakhanimann.journal.data.substances.AdministrationRoute
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Recording categories chosen by the user for one substance and route. */
@Serializable
data class PersonalDoseScale(
    val substanceName: String,
    val route: AdministrationRoute,
    val units: String,
    val light: Double,
    val common: Double,
    val strong: Double,
    val heavy: Double,
) {
    val isValid: Boolean
        get() = substanceName.isNotBlank() && units.isNotBlank() &&
            listOf(light, common, strong, heavy).all { it.isFinite() && it > 0.0 } &&
            light < common && common < strong && strong < heavy

    fun asRoaDose() = RoaDose(units, light, common, strong, heavy, isPersonalScale = true)

    companion object {
        internal fun decode(raw: String?): List<PersonalDoseScale> = raw?.let {
            runCatching { Json.decodeFromString<List<PersonalDoseScale>>(it) }
                .getOrDefault(emptyList())
                .filter { scale -> scale.isValid }
        }.orEmpty()

        internal fun encode(scales: List<PersonalDoseScale>): String = Json.encodeToString(scales)
    }
}
