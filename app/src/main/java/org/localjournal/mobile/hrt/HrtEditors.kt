package org.localjournal.mobile.hrt

import com.isaakhanimann.journal.ui.theme.JournalField
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.isaakhanimann.journal.data.substances.AdministrationRoute
import com.isaakhanimann.journal.data.substances.classes.Substance
import com.isaakhanimann.journal.localization.i18n
import com.isaakhanimann.journal.localization.i18nOrDefault
import com.isaakhanimann.journal.ui.utils.administrationRouteKey
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.UUID

private fun String.positive(): Double? = trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() && it > 0 }
private fun String.nonnegative(): Double? = trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0 }

@Composable
private fun EditDialog(
    title: String, enabled: Boolean, busy: Boolean,
    close: () -> Unit, save: () -> Unit, remove: (() -> Unit)? = null,
    body: @Composable ColumnScope.() -> Unit
) {
    AlertDialog(
        onDismissRequest = close,
        title = { Text(title) },
        text = {
            Column(
                Modifier.heightIn(max = 540.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                content = body
            )
        },
        confirmButton = { TextButton(onClick = save, enabled = enabled && !busy) { Text(i18n("common_save")) } },
        dismissButton = {
            Row {
                if (remove != null) TextButton(onClick = remove, enabled = !busy) { Text(i18n("hrt_remove")) }
                TextButton(onClick = close, enabled = !busy) { Text(i18n("common_cancel")) }
            }
        }
    )
}

@Composable
private fun <T> PickOption(items: List<T>, selected: T?, label: String, name: @Composable (T) -> String, change: (T) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { expanded = true }, enabled = items.isNotEmpty(), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.labelMedium)
                Text(selected?.let { name(it) } ?: i18n("hrt_choose"), style = MaterialTheme.typography.titleMedium)
            }
            Text("▾")
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }, modifier = Modifier.heightIn(max = 340.dp)) {
            items.forEach { item ->
                DropdownMenuItem(text = { Text(name(item)) }, onClick = { expanded = false; change(item) })
            }
        }
    }
}

@Composable
private fun NumberInput(value: String, change: (String) -> Unit, key: String) {
    JournalField(value, change, modifier = Modifier.fillMaxWidth(), label = { Text(i18n(key)) },
        singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
}

@Composable
private fun TimestampField(time: Long, change: (Long) -> Unit, labelKey: String) {
    val context = LocalContext.current
    OutlinedButton(modifier = Modifier.fillMaxWidth(), onClick = {
        val zone = ZoneId.systemDefault()
        val original = Instant.ofEpochMilli(time).atZone(zone)
        DatePickerDialog(context, { _, year, month, day ->
            TimePickerDialog(context, { _, hour, minute ->
                change(LocalDate.of(year, month + 1, day).atTime(hour, minute).atZone(zone).toInstant().toEpochMilli())
            }, original.hour, original.minute, true).show()
        }, original.year, original.monthValue - 1, original.dayOfMonth).show()
    }) { Text("${i18n(labelKey)} · ${hrtDate(time)}") }
}

private fun routes(substance: Substance?) = substance?.roas?.map { it.route }?.distinct().orEmpty()

@Composable
internal fun HrtDoseEditor(catalog: List<Substance>, busy: Boolean, close: () -> Unit, save: (HrtDose, String?) -> Unit) {
    var name by rememberSaveable { mutableStateOf<String?>(null) }
    var route by rememberSaveable { mutableStateOf<AdministrationRoute?>(null) }
    var amount by rememberSaveable { mutableStateOf("") }
    var patch by rememberSaveable { mutableStateOf(false) }
    var wear by rememberSaveable { mutableStateOf("") }
    var time by rememberSaveable { mutableLongStateOf(System.currentTimeMillis()) }
    val item = catalog.firstOrNull { it.name == name }
    val patchEnabled = route == AdministrationRoute.TRANSDERMAL && patch
    val injected = route == AdministrationRoute.INTRAMUSCULAR || route == AdministrationRoute.SUBCUTANEOUS
    var byVolume by rememberSaveable(name, route) { mutableStateOf(false) }
    var volume by rememberSaveable(name, route) { mutableStateOf("") }
    var strength by rememberSaveable(name, route) { mutableStateOf("") }
    val volumeMode = injected && byVolume
    val number = if (volumeMode) injectionMassMg(volume.positive(), strength.positive()) else amount.positive()
    val hours = wear.positive()?.takeIf { it <= 720 }
    val dose = if (item != null && route != null && number != null && (!patchEnabled || hours != null)) {
        HrtDose(item.name, checkNotNull(route), number, if (patchEnabled) "µg/day" else "mg", time,
            if (patchEnabled) time + (checkNotNull(hours) * 3_600_000).toLong() else null).takeIf { it.isValid }
    } else null
    EditDialog(i18n("hrt_entry"), dose != null, busy, close, save = {
        dose?.let {
            val note = if (volumeMode) "$volume mL × $strength mg/mL = ${java.math.BigDecimal.valueOf(it.amount).stripTrailingZeros().toPlainString()} mg" else null
            save(it, note)
        }
    }) {
        PickOption(catalog, item, i18n("hrt_drug"), { it.displayName }) { choice ->
            amount = ""; wear = ""
            name = choice.name
            route = routes(choice).singleOrNull()
            patch = false
        }
        PickOption(routes(item), route, i18n("hrt_route"),
            { i18nOrDefault(administrationRouteKey(it), it.displayText) }) { route = it; patch = false; amount = ""; wear = "" }
        if (route == AdministrationRoute.TRANSDERMAL) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(i18n("hrt_patch"))
                Switch(checked = patch, onCheckedChange = { patch = it; amount = ""; wear = "" })
            }
        }
        if (canIdentifyHrtInjection(name, route)) {
            Text(i18n("hrt_ester_identity_hint"), style = MaterialTheme.typography.bodyMedium)
            PickOption(catalog.filter { it.name in modeledEstradiolEsters }, null,
                i18n("hrt_confirm_ester"), { it.displayName }) { name = it.name }
        }
        if (injected) {
            Text(i18n("hrt_injection_input"), style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(!byVolume, { byVolume = false }, label = { Text(i18n("hrt_mass_mode")) })
                FilterChip(byVolume, { byVolume = true }, label = { Text(i18n("hrt_volume_mode")) })
            }
        }
        if (volumeMode) {
            NumberInput(volume, { volume = it }, "hrt_volume_ml")
            NumberInput(strength, { strength = it }, "hrt_strength_ml")
        } else if (route != null) {
            NumberInput(amount, { amount = it }, if (patchEnabled) "hrt_patch_rate" else "hrt_amount")
        }
        if (injected) {
            number?.let {
                Text("${i18n("hrt_mass_saved")} · ${java.math.BigDecimal.valueOf(it).stripTrailingZeros().toPlainString()} mg",
                    style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            }
            injectionModelNotice(name, route)?.let { Text(i18n(it), style = MaterialTheme.typography.bodyMedium) }

        }
        if (patchEnabled) NumberInput(wear, { wear = it }, "hrt_patch_wear")
        TimestampField(time, { time = it }, "hrt_time")
    }
}

@Composable
internal fun HrtInjectionFormEditor(
    catalog: List<Substance>, busy: Boolean, close: () -> Unit, save: (String) -> Unit
) {
    var name by rememberSaveable { mutableStateOf<String?>(null) }
    val choices = catalog.filter { it.name in modeledEstradiolEsters }
    EditDialog(i18n("hrt_confirm_ester"), name != null, busy, close, save = { name?.let(save) }) {
        Text(i18n("hrt_ester_identity_hint"))
        PickOption(choices, choices.firstOrNull { it.name == name }, i18n("hrt_drug"), { it.displayName }) {
            name = it.name
        }
    }
}

@Composable
internal fun HrtPlanEditor(
    catalog: List<Substance>, original: HrtPlan?, trial: Boolean, busy: Boolean,
    close: () -> Unit, save: (HrtPlan) -> Unit, remove: (() -> Unit)?
) {
    var name by rememberSaveable(original?.id) { mutableStateOf(original?.name) }
    var route by rememberSaveable(original?.id) { mutableStateOf(original?.route) }
    var amount by rememberSaveable(original?.id) { mutableStateOf(original?.amountMg?.toString().orEmpty()) }
    var spacing by rememberSaveable(original?.id) { mutableStateOf(original?.everyDays?.toString().orEmpty()) }
    var times by rememberSaveable(original?.id) { mutableStateOf(original?.minutes?.joinToString(", ", transform = ::clockMinute).orEmpty()) }
    var alert by rememberSaveable(original?.id) { mutableStateOf(original?.alert ?: true) }
    var day by rememberSaveable(original?.id) { mutableLongStateOf(original?.startDay ?: LocalDate.now().toEpochDay()) }
    val drug = catalog.firstOrNull { it.name == name }
    val slots = parseHrtSlots(times)
    val interval = spacing.toIntOrNull()?.takeIf { it in 1..365 }
    val number = amount.positive()
    val plan = if (drug != null && route != null && number != null && interval != null && slots != null) {
        HrtPlan(original?.id ?: "", drug.name, checkNotNull(route), number, day, interval, slots,
            enabled = if (trial) true else original?.enabled ?: true, alert = !trial && alert)
    } else null
    EditDialog(i18n(if (trial) "hrt_what_if" else "hrt_plans"), plan != null, busy, close, save = {
        plan?.let { save(it.copy(id = it.id.ifBlank { UUID.randomUUID().toString() })) }
    }, remove = remove) {
        if (trial) Text(i18n("hrt_what_if_note"))
        PickOption(catalog, drug, i18n("hrt_drug"), { it.displayName }) { choice ->
            name = choice.name; route = routes(choice).singleOrNull()
        }
        PickOption(routes(drug), route, i18n("hrt_route"),
            { i18nOrDefault(administrationRouteKey(it), it.displayText) }) { route = it }
        NumberInput(amount, { amount = it }, "hrt_amount")
        NumberInput(spacing, { spacing = it }, "hrt_every_days")
        JournalField(times, { times = it }, modifier = Modifier.fillMaxWidth(), label = { Text(i18n("hrt_daily_times")) },
            placeholder = { Text("08:00, 20:00") }, singleLine = true)
        if (times.isNotBlank() && slots == null) Text(i18n("hrt_bad_times"), color = MaterialTheme.colorScheme.error)
        val zone = ZoneId.systemDefault()
        val context = LocalContext.current
        val date = LocalDate.ofEpochDay(day)
        OutlinedButton(onClick = {
            DatePickerDialog(context, { _, year, month, chosen ->
                day = LocalDate.of(year, month + 1, chosen).toEpochDay()
            }, date.year, date.monthValue - 1, date.dayOfMonth).show()
        }) { Text("${i18n("hrt_start_day")} · ${date.atStartOfDay(zone).toLocalDate()}") }
        if (!trial) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(i18n("enh_alarm_title"))
            Switch(checked = alert, onCheckedChange = { alert = it })
        }
    }
}

internal fun parseHrtSlots(text: String): List<Int>? {
    val segments = text.split(',', '，').map { it.trim() }
    if (segments.size !in 1..8 || segments.any { it.isEmpty() }) return null
    return segments.map { value ->
        val time = runCatching { LocalTime.parse(value) }.getOrNull() ?: return null
        if (time.second != 0 || time.nano != 0) return null
        time.hour * 60 + time.minute
    }.distinct().sorted()
}

@Composable
internal fun HrtLabEditor(old: HrtLab?, busy: Boolean, close: () -> Unit, save: (HrtLab) -> Unit, remove: (() -> Unit)?) {
    var channel by rememberSaveable(old?.id) { mutableStateOf(old?.channel ?: HrtChannel.Estradiol) }
    var units by rememberSaveable(old?.id) { mutableStateOf(old?.units ?: channel.units) }
    var input by rememberSaveable(old?.id) { mutableStateOf(old?.amount?.toString().orEmpty()) }
    var time by rememberSaveable(old?.id) { mutableLongStateOf(old?.time ?: System.currentTimeMillis()) }
    val alternatives = when (channel) {
        HrtChannel.Estradiol -> listOf(channel.units, "pmol/L")
        HrtChannel.Testosterone -> listOf(channel.units, "nmol/L")
        HrtChannel.Cyproterone -> listOf(channel.units)
    }
    val value = input.positive()
    EditDialog(i18n("hrt_labs"), value != null, busy, close, save = {
        value?.let { save(HrtLab(old?.id ?: UUID.randomUUID().toString(), channel, it, units, time)) }
    }, remove = remove) {
        PickOption(HrtChannel.entries, channel, i18n("hrt_analyte"), { it.label }) { if (channel != it) input = ""; channel = it; units = it.units }
        PickOption(alternatives, units, i18n("hrt_units"), { it }) { units = it }
        NumberInput(input, { input = it }, "hrt_lab_value")
        TimestampField(time, { time = it }, "hrt_time")
    }
}

@Composable
internal fun HrtStockEditor(catalog: List<Substance>, old: HrtStock?, busy: Boolean, close: () -> Unit,
    save: (HrtStock) -> Unit, remove: (() -> Unit)?) {
    var name by rememberSaveable(old?.id) { mutableStateOf(old?.name) }
    var amount by rememberSaveable(old?.id) { mutableStateOf(old?.amountMg?.toString().orEmpty()) }
    var low by rememberSaveable(old?.id) { mutableStateOf(old?.lowMg?.toString().orEmpty()) }
    var time by rememberSaveable(old?.id) { mutableLongStateOf(old?.baselineTime ?: System.currentTimeMillis()) }
    val drug = catalog.firstOrNull { it.name == name }
    val quantity = amount.nonnegative()
    val threshold = low.nonnegative()
    EditDialog(i18n("hrt_stock"), drug != null && quantity != null && threshold != null, busy, close, save = {
        if (drug != null && quantity != null && threshold != null)
            save(HrtStock(old?.id ?: UUID.randomUUID().toString(), drug.name, quantity, time, threshold))
    }, remove = remove) {
        PickOption(catalog, drug, i18n("hrt_drug"), { it.displayName }) { name = it.name }
        NumberInput(amount, { amount = it }, "hrt_stock_amount")
        NumberInput(low, { low = it }, "hrt_stock_low")
        TimestampField(time, { time = it }, "hrt_stock_date")
    }
}

@Composable
internal fun HrtWeightEditor(old: Double?, busy: Boolean, close: () -> Unit, save: (Double?) -> Unit) {
    var weight by rememberSaveable { mutableStateOf(old?.toString().orEmpty()) }
    val value = weight.positive()?.takeIf { it in 10.0..500.0 }
    EditDialog(i18n("hrt_weight"), weight.isBlank() || value != null, busy, close, save = { save(value) }) {
        NumberInput(weight, { weight = it }, "hrt_weight")
        Text(i18n("hrt_weight_note"))
    }
}

@Composable
internal fun HrtParameterEditor(old: HrtParameters, busy: Boolean, close: () -> Unit, save: (HrtParameters) -> Unit) {
    var e2 by rememberSaveable { mutableStateOf(old.estradiolClearanceMultiplier.toString()) }
    var t by rememberSaveable { mutableStateOf(old.testosteroneClearanceMultiplier.toString()) }
    var minutes by rememberSaveable { mutableStateOf(old.sublingualMinutes.toString()) }
    var calibrated by rememberSaveable { mutableStateOf(old.useCalibration) }
    val e2Value = e2.positive()?.takeIf { it in .1..10.0 }
    val tValue = t.positive()?.takeIf { it in .1..10.0 }
    val hold = minutes.toIntOrNull()?.takeIf { it in 1..60 }
    EditDialog(i18n("hrt_model_parameters"), e2Value != null && tValue != null && hold != null, busy, close, save = {
        if (e2Value != null && tValue != null && hold != null) save(HrtParameters(e2Value, tValue, hold, calibrated))
    }) {
        Text(i18n("hrt_model_params_note"))
        NumberInput(e2, { e2 = it }, "hrt_e2_clear")
        NumberInput(t, { t = it }, "hrt_t_clear")
        NumberInput(minutes, { minutes = it }, "hrt_hold")
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Switch(checked = calibrated, onCheckedChange = { calibrated = it })
            Text(i18n("hrt_calibrate"))
        }
        Text(i18n("hrt_calibration_note"))
        TextButton(onClick = { e2 = "1.0"; t = "1.0"; minutes = "10"; calibrated = false }) {
            Text(i18n("hrt_reset_parameters"))
        }
    }
}
