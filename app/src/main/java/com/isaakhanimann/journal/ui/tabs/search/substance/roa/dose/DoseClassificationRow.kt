/*
 * Copyright (c) 2024. Isaak Hanimann.
 * This file is part of PsychonautWiki Journal.
 *
 * PsychonautWiki Journal is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or (at
 * your option) any later version.
 *
 * PsychonautWiki Journal is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with PsychonautWiki Journal.  If not, see https://www.gnu.org/licenses/gpl-3.0.en.html.
 */

package com.isaakhanimann.journal.ui.tabs.search.substance.roa.dose

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.isaakhanimann.journal.data.substances.classes.roa.DoseClass
import com.isaakhanimann.journal.localization.i18n
import com.isaakhanimann.journal.ui.tabs.search.substance.roa.toReadableString

@Preview
@Composable
fun DoseClassificationPreview() {
    DoseClassificationRow(lightMin = 20.0, commonMin = 50.0, strongMin = 90.0, heavyMin = 120.0, unit = "mg")
}

@Composable
fun DoseClassificationRow(
    lightMin: Double?,
    commonMin: Double?,
    strongMin: Double?,
    heavyMin: Double?,
    unit: String,
    modifier: Modifier = Modifier
) {
    val isDarkTheme = isSystemInDarkTheme()
    fun range(lower: Double?, upper: Double?): String? = when {
        lower == null -> null
        upper == null -> "≥ ${lower.toReadableString()} $unit"
        else -> "${lower.toReadableString()}–${upper.toReadableString()} $unit"
    }

    val bands = listOf(
        Triple(DoseClass.THRESHOLD, "dose_band_threshold", lightMin?.let { "< ${it.toReadableString()} $unit" }),
        Triple(DoseClass.LIGHT, "dose_band_light", range(lightMin, commonMin)),
        Triple(DoseClass.COMMON, "dose_band_common", range(commonMin, strongMin)),
        Triple(DoseClass.STRONG, "dose_band_strong", range(strongMin, heavyMin)),
        Triple(DoseClass.HEAVY, "dose_band_heavy", range(heavyMin, null))
    )
    val values = bands.mapNotNull { (doseClass, key, value) ->
        if (value == null) null else DoseValue(value, i18n(key), doseClass.getComposeColor(isDarkTheme))
    }
    DoseValueStrip(values, modifier)
}

internal data class DoseValue(val value: String, val label: String? = null, val color: Color = Color.Unspecified)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DoseValueStrip(values: List<DoseValue>, modifier: Modifier = Modifier) {
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        values.forEach { item ->
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surfaceVariant,
            ) {
                Column(
                    modifier = Modifier.defaultMinSize(minWidth = 56.dp).padding(horizontal = 8.dp, vertical = 5.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(item.value, style = MaterialTheme.typography.labelLarge)
                    item.label?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = item.color) }
                }
            }
        }
    }
}
