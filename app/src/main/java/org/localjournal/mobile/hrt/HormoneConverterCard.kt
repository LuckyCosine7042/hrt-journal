package org.localjournal.mobile.hrt

import com.isaakhanimann.journal.ui.theme.JournalField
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
internal fun HormoneConverterCard() {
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
        when (hormone) {
            LabHormone.Estradiol -> {
                Text(i18n("lab_e2_target", mapOf("range" to "${format.format(convertReference(100.0))}–${format.format(convertReference(200.0))} ${to.label}")))
                Text(i18n("lab_e2_ranges"))
            }
            LabHormone.Testosterone -> Text(i18n("lab_t_target", mapOf("limit" to "<${format.format(convertReference(50.0))} ${to.label}")))
            else -> Text(i18n("lab_reference_local"))
        }
        if (hormone == LabHormone.Prolactin) Text(i18n("lab_prl_factor"), style = MaterialTheme.typography.bodySmall)
        Text(i18n("lab_reference_note"), style = MaterialTheme.typography.bodySmall)
        TextButton(onClick = { openLink("https://mtf.wiki/zh-cn/converter") }) { Text("MtF.wiki") }
        if (hormone == LabHormone.Testosterone) {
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
            val comparison = when {
                concentration == null -> null
                isEstradiol && concentration < 100.0 -> "lab_levels_below"
                isEstradiol && concentration <= 200.0 || !isEstradiol && concentration < 50.0 -> "lab_levels_within"
                else -> "lab_levels_above"
            }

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
                    if (comparison != null) {
                        Text(i18n(comparison), style = MaterialTheme.typography.labelLarge, color = colors.primary)
                    }
                    if (isEstradiol) {
                        Text(i18n("lab_e2_ranges"), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                    }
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
