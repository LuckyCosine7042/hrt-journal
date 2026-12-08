package org.localjournal.mobile.hrt

import com.isaakhanimann.journal.ui.theme.JournalField
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.height
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.isaakhanimann.journal.localization.i18n
import com.isaakhanimann.journal.ui.utils.rememberOpenLink
import java.text.DecimalFormat

@Composable
internal fun HormoneConverterCard(labs: List<HrtLab>, now: Long) {
    var hormone by rememberSaveable { mutableStateOf(LabHormone.Estradiol) }
    var amount by rememberSaveable { mutableStateOf("") }
    var fromIndex by rememberSaveable { mutableIntStateOf(0) }
    var toIndex by rememberSaveable { mutableIntStateOf(1) }
    val units = remember(hormone) { hormone.units }
    val from = units[fromIndex]
    val to = units[toIndex]
    val result = amount.trim().replace(',', '.').toDoubleOrNull()?.let { convertHormone(it, from, to) }
    val format = remember { DecimalFormat("0.######") }
    val openLink = rememberOpenLink()

    TrackerCard {
        Text(i18n("lab_convert_title"), style = MaterialTheme.typography.titleLarge)
        ConverterSelector(i18n("lab_convert_hormone"), i18n("lab_hormone_${hormone.label}")) {
            LabHormone.entries.forEach { item ->
                DropdownMenuItem(text = { Text(i18n("lab_hormone_${item.label}")) }, onClick = {
                    hormone = item
                    fromIndex = 0
                    toIndex = 1
                    amount = ""
                    it()
                })
            }
        }
        JournalField(
            value = amount,
            onValueChange = { amount = it.take(32) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(i18n("lab_convert_value")) },
            singleLine = true,
            isError = amount.isNotBlank() && result == null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ConverterSelector(i18n("lab_convert_from"), from.label, Modifier.weight(1f)) { close ->
                units.forEachIndexed { index, unit ->
                    DropdownMenuItem(text = { Text(unit.label) }, onClick = { fromIndex = index; close() })
                }
            }
            IconButton(onClick = {
                val previous = fromIndex
                fromIndex = toIndex
                toIndex = previous
                result?.let { amount = it.toString() }
            }) { Icon(Icons.Outlined.SwapHoriz, i18n("lab_convert_swap")) }
            ConverterSelector(i18n("lab_convert_to"), to.label, Modifier.weight(1f)) { close ->
                units.forEachIndexed { index, unit ->
                    DropdownMenuItem(text = { Text(unit.label) }, onClick = { toIndex = index; close() })
                }
            }
        }
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.primaryContainer
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(i18n("lab_convert_result"), style = MaterialTheme.typography.labelLarge)
                Text(
                    result?.let { if (it in 0.0..0.000001 && it > 0.0) it.toString() else format.format(it) } ?: "—",
                    style = MaterialTheme.typography.headlineMedium
                )
                Text(to.label, style = MaterialTheme.typography.bodyMedium)
            }
        }
        HorizontalDivider()
        Text(i18n("lab_reference_title"), style = MaterialTheme.typography.titleMedium)
        fun convertReference(value: Double) = requireNotNull(convertHormone(value, units.first(), to))
        val referenceFormat = remember { DecimalFormat("0.##") }
        fun referenceText(value: Double) = if (value > 0.0 && value < .01) format.format(value) else referenceFormat.format(value)
        val channel = when (hormone) {
            LabHormone.Estradiol -> HrtChannel.Estradiol
            LabHormone.Testosterone -> HrtChannel.Testosterone
            else -> null
        }
        if (channel == null) Text(i18n("lab_reference_local")) else {
            val lab = remember(labs, channel, now) { latestHrtMeasurement(labs, channel, now) }
            val measured = lab?.concentration()?.let(::convertReference)
            val value = if (amount.isBlank()) measured else result
            val label = if (amount.isBlank()) "lab_latest_comparison" else "lab_input_comparison"
            val low = convertReference(if (channel == HrtChannel.Estradiol) 100.0 else 0.0)
            val high = convertReference(if (channel == HrtChannel.Estradiol) 200.0 else 50.0)
            val range = "${referenceText(low)}–${referenceText(high)} ${to.label}"
            val limit = "<${referenceText(high)} ${to.label}"
            Text(i18n(if (channel == HrtChannel.Estradiol) "lab_e2_target" else "lab_t_target",
                mapOf("range" to range, "limit" to limit)), style = MaterialTheme.typography.titleMedium)
            if (value != null) Text("${i18n(label)} · ${referenceText(value)} ${to.label}")
            if (amount.isBlank() && lab != null) Text(i18n("lab_levels_sample", mapOf("date" to hrtDate(lab.time))))
            ReferenceBand(low, high, value)
            if (channel == HrtChannel.Estradiol) {
                Text(i18n("lab_e2_phases"), style = MaterialTheme.typography.labelLarge)
                Text("${i18n("lab_phase_follicular")}   ${referenceText(convertReference(30.0))}–${referenceText(convertReference(100.0))} ${to.label}")
                Text("${i18n("lab_phase_luteal")}   ${referenceText(convertReference(70.0))}–${referenceText(convertReference(300.0))} ${to.label}")
            }
        }
        if (hormone == LabHormone.Prolactin) Text(i18n("lab_prl_factor"), style = MaterialTheme.typography.bodySmall)
        Text(i18n("lab_reference_note"), style = MaterialTheme.typography.bodySmall)
        TextButton(onClick = { openLink("https://mtf.wiki/zh-cn/converter") }) { Text("MtF.wiki") }
        if (channel != null) {
            TextButton(onClick = { openLink("https://academic.oup.com/jcem/article/102/11/3869/4157558") }) {
                Text(i18n("lab_reference_guideline"))
            }
        }
    }
}

@Composable
private fun ConverterSelector(label: String, value: String, modifier: Modifier = Modifier.fillMaxWidth(), choices: @Composable (() -> Unit) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth()) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(label, style = MaterialTheme.typography.labelSmall)
                Text(value, style = MaterialTheme.typography.labelLarge)
            }
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) { choices { open = false } }
    }
}
internal fun latestHrtMeasurement(labs: List<HrtLab>, channel: HrtChannel, now: Long): HrtLab? =
    labs.asSequence().filter { it.channel == channel && it.time <= now && it.concentration() != null }.maxByOrNull { it.time }

@Composable
internal fun HrtLevelSummary(
    labs: List<HrtLab>,
    now: Long,
    openLabs: () -> Unit,
    openConverter: () -> Unit,
) {
    val format = remember { DecimalFormat("0.##") }
    val openLink = rememberOpenLink()
    val colors = MaterialTheme.colorScheme
    TrackerCard {
        Text(i18n("lab_levels_title"), style = MaterialTheme.typography.headlineSmall)
        Text(i18n("lab_levels_intro"), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
        TextButton(onClick = openConverter) { Text(i18n("lab_convert_title")) }
        listOf(HrtChannel.Estradiol, HrtChannel.Testosterone).forEach { channel ->
            val lab = remember(labs, channel, now) { latestHrtMeasurement(labs, channel, now) }
            val concentration = lab?.concentration()
            val isEstradiol = channel == HrtChannel.Estradiol
            Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, color = colors.surfaceContainer) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(i18n("lab_hormone_${channel.label}"), style = MaterialTheme.typography.titleMedium)
                    if (concentration != null) {
                        Text("${format.format(concentration)} ${channel.units}", style = MaterialTheme.typography.headlineMedium)
                        Text(i18n("lab_levels_sample", mapOf("date" to hrtDate(lab.time))),
                            style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                    } else {
                        Text(i18n("lab_levels_missing"), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                    }
                    Text(i18n(if (isEstradiol) "lab_e2_target" else "lab_t_target", mapOf(
                        "range" to "100–200 ${channel.units}", "limit" to "<50 ${channel.units}"
                    )), style = MaterialTheme.typography.bodyMedium)
                    ReferenceBand(if (isEstradiol) 100.0 else 0.0, if (isEstradiol) 200.0 else 50.0, concentration)
                }
            }
        }
        Text(i18n("lab_reference_note"), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        TextButton(onClick = openLabs) { Text(i18n("hrt_labs")) }
        TextButton(onClick = { openLink("https://mtf.wiki/zh-cn/converter") }) { Text("MtF.wiki") }
        TextButton(onClick = { openLink("https://academic.oup.com/jcem/article/102/11/3869/4157558") }) {
            Text(i18n("lab_reference_guideline"))
        }
    }
}

@Composable
private fun ReferenceBand(low: Double, high: Double, value: Double?) {
    val colors = MaterialTheme.colorScheme
    Canvas(Modifier.fillMaxWidth().height(28.dp)) {
        val inset = 8.dp.toPx()
        val width = (size.width - 2 * inset).coerceAtLeast(0f)
        fun x(v: Double) = inset + width * (v / (high * 1.5)).coerceIn(0.0, 1.0).toFloat()
        val y = center.y
        drawLine(colors.surfaceVariant, Offset(inset, y), Offset(inset + width, y), 8.dp.toPx(), StrokeCap.Round)
        drawLine(colors.primary, Offset(x(low), y), Offset(x(high), y), 8.dp.toPx(), StrokeCap.Round)
        value?.let {
            drawCircle(colors.surface, 7.dp.toPx(), Offset(x(it), y))
            drawCircle(colors.onSurface, 5.dp.toPx(), Offset(x(it), y))
        }
    }
    val tickFormat = remember(low, high) { DecimalFormat(if (high < 1.0) "0.######" else "0.##") }
    Box(Modifier.fillMaxWidth()) {
        for (limit in listOf(low, high)) {
            val fraction = (limit / (high * 1.5)).toFloat()
            Text(tickFormat.format(limit), Modifier.align(androidx.compose.ui.BiasAlignment(2f * fraction - 1f, 0f)),
                style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
        }
    }
    Text(i18n(if (value == null) "lab_reference_empty" else "lab_reference_band"),
        style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
    if (value != null) {
        val comparison = when {
            value < low -> "lab_levels_below"
            value > high || (low == 0.0 && value == high) -> "lab_levels_above"
            else -> "lab_levels_within"
        }
        Text(i18n(comparison), style = MaterialTheme.typography.labelLarge)
    }
}
