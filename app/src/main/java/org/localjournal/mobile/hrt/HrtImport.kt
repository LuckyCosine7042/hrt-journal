package org.localjournal.mobile.hrt

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import com.isaakhanimann.journal.data.substances.AdministrationRoute
import com.isaakhanimann.journal.data.substances.classes.Substance
import com.isaakhanimann.journal.localization.i18n
import java.io.ByteArrayOutputStream
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.*

internal val hrtWebsiteNames = mapOf(
    "E2" to "Estradiol", "EB" to "Estradiol benzoate", "EV" to "Estradiol valerate",
    "EC" to "Estradiol cypionate", "EN" to "Estradiol enanthate", "EU" to "Estradiol undecylate",
    "CPA" to "Cyproterone acetate", "SPIRO" to "Spironolactone", "BICA" to "Bicalutamide",
    "MPA" to "Medroxyprogesterone acetate", "LEUP" to "Leuprorelin", "TRIP" to "Triptorelin",
    "RLX" to "Raloxifene", "T" to "Testosterone", "TC" to "Testosterone cypionate",
    "TE" to "Testosterone enanthate", "TU" to "Testosterone undecanoate",
)

internal data class HrtWebsiteImport(val doses: List<HrtDose>, val labs: List<HrtLab>, val weight: Double?, val skipped: Int)

private fun JsonObject.text(key: String): String? = (get(key) as? JsonPrimitive)?.contentOrNull
private fun JsonObject.number(key: String): Double? = (get(key) as? JsonPrimitive)?.doubleOrNull?.takeIf { it.isFinite() }
private fun JsonObject.array(key: String) = (get(key) as? JsonArray).orEmpty()
private fun JsonObject.timeMs(): Long? = number("timeH")?.times(3_600_000.0)
    ?.takeIf { it in -2_208_988_800_000.0..7_258_118_400_000.0 }?.toLong()

internal fun readHrtWebsiteImport(raw: String, knownNames: Set<String>): HrtWebsiteImport {
    val parsed = Json.parseToJsonElement(raw)
    val root = when (parsed) {
        is JsonObject -> parsed
        is JsonArray -> JsonObject(mapOf("events" to parsed))
        else -> error("Unsupported backup")
    }
    val modes = (root["modes"] as? JsonObject)?.values.orEmpty().filterIsInstance<JsonObject>()
    val sections = if (modes.isEmpty()) listOf(root) else modes
    require(sections.any { "events" in it || "labResults" in it })
    var skipped = 0
    val doses = mutableListOf<HrtDose>()
    val labs = mutableListOf<HrtLab>()
    sections.forEach { section ->
        val source = section.array("events")
        val events = source.filterIsInstance<JsonObject>().sortedBy { it.timeMs() ?: Long.MAX_VALUE }
        skipped += source.size - events.size
        val patchRemovals = events.filter { it.text("route") == "patchRemove" }.toMutableList()
        for (event in events) {
            val via = event.text("route")
            if (via == "patchRemove") continue
            val ester = event.text("ester")
            val name = hrtWebsiteNames[ester]
            val time = event.timeMs()
            val extras = event["extras"] as? JsonObject ?: JsonObject(emptyMap())
            val route = when (via) {
                "injection" -> AdministrationRoute.INTRAMUSCULAR
                "sc" -> AdministrationRoute.SUBCUTANEOUS
                "oral" -> AdministrationRoute.ORAL
                "sublingual" -> AdministrationRoute.SUBLINGUAL
                "gel", "patchApply" -> AdministrationRoute.TRANSDERMAL
                else -> null
            }
            if (name == null || name !in knownNames || time == null || route == null) { skipped++; continue }
            var end: Long? = null
            val units: String
            val amount: Double?
            if (via == "patchApply") {
                val removal = patchRemovals.firstOrNull { it.text("ester") == ester && (it.timeMs() ?: 0) > time }
                end = removal?.timeMs() ?: extras.number("patchWearH")?.takeIf { it > 0 }
                    ?.let { time + (it * 3_600_000).toLong() }
                units = "µg/day"
                amount = extras.number("releaseRateUGPerDay")
                if (amount != null && end != null && removal != null) patchRemovals.remove(removal)
            } else {
                units = "mg"
                amount = event.number("doseMG")
            }
            if (amount == null) { skipped++; continue }
            val dose = HrtDose(name, route, amount, units, time, end)
            if (dose.isValid) doses += dose else skipped++
        }
        skipped += patchRemovals.size
        for (item in section.array("labResults")) {
            val lab = item as? JsonObject
            val unit = when (lab?.text("unit").orEmpty().lowercase()) {
                "pg/ml" -> HrtChannel.Estradiol to "pg/mL"
                "pmol/l" -> HrtChannel.Estradiol to "pmol/L"
                "ng/dl" -> HrtChannel.Testosterone to "ng/dL"
                "nmol/l" -> HrtChannel.Testosterone to "nmol/L"
                else -> null
            }
            val time = lab?.timeMs()
            val value = lab?.number("concValue")
            if (unit == null || time == null || value == null || value <= 0) { skipped++; continue }
            labs += HrtLab(UUID.randomUUID().toString(), unit.first, value, unit.second, time)
        }
    }
    val weight = (root.number("weightKG") ?: root.number("weightKg") ?: root.number("weight"))
        ?.takeIf { it in 10.0..500.0 }
    require(doses.isNotEmpty() || labs.isNotEmpty())
    return HrtWebsiteImport(doses.distinct(), labs, weight, skipped)
}

@Composable
internal fun HrtImportButton(catalog: List<Substance>, enabled: Boolean, onConfirm: (HrtWebsiteImport) -> Unit) {
    val context = LocalContext.current
    var preview by remember { mutableStateOf<HrtWebsiteImport?>(null) }
    var error by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        loading = true
        error = false
        scope.launch {
            try {
                preview = withContext(Dispatchers.IO) {
                    val stream = context.contentResolver.openInputStream(uri) ?: error("Cannot open backup")
                    val bytes = stream.use { input ->
                        val output = ByteArrayOutputStream()
                        val buffer = ByteArray(8192)
                        while (true) {
                            val count = input.read(buffer)
                            if (count < 0) break
                            require(output.size() + count <= 8 * 1024 * 1024)
                            output.write(buffer, 0, count)
                        }
                        output.toByteArray()
                    }
                    readHrtWebsiteImport(bytes.toString(Charsets.UTF_8).removePrefix("﻿"), catalog.map { it.name }.toSet())
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                error = true
            } finally {
                loading = false
            }
        }
    }
    TextButton(onClick = { launcher.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) },
        enabled = enabled && !loading) { Text(i18n("hrt_import_website")) }
    if (error) Text(i18n("hrt_import_error"))
    preview?.let { data ->
        AlertDialog(
            onDismissRequest = { preview = null },
            title = { Text(i18n("hrt_import_website")) },
            text = { Text(i18n("hrt_import_preview", mapOf(
                "doses" to data.doses.size.toString(), "labs" to data.labs.size.toString(), "skipped" to data.skipped.toString()
            ))) },
            confirmButton = { TextButton(onClick = { preview = null; onConfirm(data) }) { Text(i18n("common_import")) } },
            dismissButton = { TextButton(onClick = { preview = null }) { Text(i18n("common_cancel")) } }
        )
    }
}
