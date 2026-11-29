package org.localjournal.mobile.storage

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.util.UUID

internal data class TransferMedication(val id: String, val drug: String, val minute: Int?,
    val createdAt: Long, val scheduleFrom: Long, val active: Boolean)

class RestorePreview internal constructor(
    internal val medications: List<TransferMedication>,
    internal val events: List<MedicationEventRow>
) {
    val medicationCount: Int get() = medications.size
    val eventCount: Int get() = events.size
}

private fun JSONObject.id(name: String): String = getString(name).also { require(UUID.fromString(it).toString() == it) }
private inline fun <T> JSONArray.readRows(read: (JSONObject) -> T): List<T> =
    List(length().also { require(it <= 50_000) }) { read(getJSONObject(it)) }

internal fun decodeRestore(document: JSONObject): RestorePreview {
    val version = document.getInt("formatVersion")
    require(version == 2 || version == 3)
    val meds = document.getJSONArray("medications").readRows {
        require(it.has("minute"))
        val minute = if (it.isNull("minute")) null else it.getInt("minute").also { value -> require(value in 0..1439) }
        TransferMedication(it.id("id"), it.getString("drug").also { drug -> require(drug.isNotBlank()) },
            minute, it.getLong("createdAt"), it.getLong("scheduleFrom"), it.getBoolean("active"))
    }
    val medIds = meds.map { it.id }.toSet()
    val events = document.getJSONArray("history").readRows {
        val med = it.id("medicationId")
        require(med in medIds)
        val date = it.getString("occurrence")
        require(LocalDate.parse(date).toString() == date)
        MedicationEventRow(med, date, it.getLong("dueAt"), it.getLong("recordedAt"),
            it.getString("status").also { s -> require(s == "TAKEN" || s == "MISSED") })
    }
    require(medIds.size == meds.size)
    require(events.map { it.medicationId to it.occurrence }.toSet().size == events.size)
    return RestorePreview(meds, events)
}
