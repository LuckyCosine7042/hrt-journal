package com.isaakhanimann.journal.ui.tabs.search.substance.roa.dose

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.isaakhanimann.journal.data.substances.classes.roa.RoaDoseLabel
import com.isaakhanimann.journal.localization.i18n
import com.isaakhanimann.journal.ui.tabs.search.substance.roa.toReadableString

@Composable
fun RoaDoseLabels(labels: List<RoaDoseLabel>, openSource: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        labels.forEach { label ->
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(label.product, style = MaterialTheme.typography.titleSmall)
                DoseValueStrip(label.strengths.map {
                    DoseValue(i18n(label.unitKey, mapOf("values" to it.toReadableString())))
                })
                val initial = label.adultMddInitialMgPerDay
                if (initial != null) {
                    val initialUpper = label.adultMddInitialUpperMgPerDay
                    val initialText = if (initialUpper != null && initialUpper > initial) {
                        "${initial.toReadableString()}–${initialUpper.toReadableString()}"
                    } else {
                        initial.toReadableString()
                    }
                    Text(i18n("dose_label_mdd"), style = MaterialTheme.typography.bodySmall)
                    val values = buildList {
                        add(DoseValue(
                            i18n("dose_label_daily", mapOf("dose" to initialText)),
                            i18n("dose_label_initial_short")
                        ))
                        label.adultMddUpperMgPerDay?.let { upper ->
                            add(DoseValue(
                                i18n("dose_label_daily", mapOf("dose" to upper.toReadableString())),
                                i18n("dose_label_upper_short")
                            ))
                        }
                    }
                    DoseValueStrip(values)
                }
                TextButton(onClick = { openSource(label.source) }) { Text(i18n("roa_reference_source")) }
            }
        }
    }
}
