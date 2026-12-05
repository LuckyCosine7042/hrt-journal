/*
 * Copyright (c) 2023. Isaak Hanimann.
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

package com.isaakhanimann.journal.ui.tabs.journal.experience.components

import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.isaakhanimann.journal.data.room.experiences.entities.AdaptiveColor
import com.isaakhanimann.journal.ui.tabs.journal.experience.models.IngestionElement
import com.isaakhanimann.journal.ui.tabs.journal.experience.timeline.AllTimelines
import com.isaakhanimann.journal.ui.tabs.journal.experience.timeline.AllTimelinesModel
import com.isaakhanimann.journal.ui.tabs.journal.experience.timeline.InteractiveTimeline
import com.isaakhanimann.journal.ui.tabs.journal.experience.timeline.DataForOneRating
import com.isaakhanimann.journal.ui.tabs.journal.experience.timeline.DataForOneTimedNote
import com.isaakhanimann.journal.ui.tabs.journal.experience.components.TimeDisplayOption

@Composable
fun ExperienceEffectTimelines(
    ingestionElements: List<IngestionElement>,
    dataForRatings: List<DataForOneRating>,
    dataForTimedNotes: List<DataForOneTimedNote>,
    modifier: Modifier,
    areSubstanceHeightsIndependent: Boolean = false,
    perSubstance: Boolean = false,
    onExpand: ((String?) -> Unit)? = null,
    initialSubstance: String? = null,

) {
    val effectTimelines = remember(ingestionElements, areSubstanceHeightsIndependent) {
        val allIngestions = ingestionElements.map { it.ingestionWithCompanionAndCustomUnit }
        ingestionElements.map { oneElement ->
            val horizontalWeight = if (oneElement.numDots == null) {
                0.5f
            } else if (oneElement.numDots > 4) {
                1f
            } else {
                oneElement.numDots.toFloat() / 4f
            }
            return@map DataForOneEffectLine(
                substanceName = oneElement.ingestionWithCompanionAndCustomUnit.ingestion.substanceName,
                route = oneElement.ingestionWithCompanionAndCustomUnit.ingestion.administrationRoute,
                roaDuration = oneElement.roaDuration,
                height = if (areSubstanceHeightsIndependent) {
                    getHeightBetween0And1(
                        ingestion = oneElement.ingestionWithCompanionAndCustomUnit,
                        allIngestions = allIngestions
                    )
                } else {
                    getStrengthRelativeToCommonDose(
                        ingestion = oneElement.ingestionWithCompanionAndCustomUnit,
                        allIngestions = allIngestions,
                        roaDose = oneElement.roaDose
                    )
                },
                horizontalWeight = horizontalWeight,
                color = AdaptiveColor.forSubstance(
                    oneElement.ingestionWithCompanionAndCustomUnit.ingestion.substanceName,
                    oneElement.ingestionWithCompanionAndCustomUnit.substanceCompanion?.color
                ),
                startTime = oneElement.ingestionWithCompanionAndCustomUnit.ingestion.time,
                endTime = oneElement.ingestionWithCompanionAndCustomUnit.ingestion.endTime,
                kineticCurve = oneElement.referenceCurveForTimeline()
            )
        }
    }
    if (perSubstance) {
        val labels = remember(ingestionElements) { ingestionElements.associate {
            it.ingestionWithCompanionAndCustomUnit.ingestion.substanceName to it.displayName
        } }
        val groups = remember(effectTimelines) { effectTimelines.groupBy { it.substanceName } }
        var selected by rememberSaveable(initialSubstance) { mutableStateOf(initialSubstance) }
        val name = selected?.takeIf { it in groups }
        val lines = groups[name] ?: effectTimelines
        val holder = rememberSaveableStateHolder()
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (groups.size > 1) FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(selected = name == null, onClick = { selected = null },
                    label = { Text(com.isaakhanimann.journal.localization.i18n("curve_together")) })
                groups.keys.forEach { item ->
                    FilterChip(selected = item == name, onClick = { selected = item }, label = { Text(labels[item] ?: item) },
                        leadingIcon = {
                            val color = groups.getValue(item).first().color.getComposeColor(
                                androidx.compose.foundation.isSystemInDarkTheme())
                            androidx.compose.foundation.Canvas(Modifier.size(10.dp)) { drawCircle(color) }
                        })
                }
            } else if (groups.size == 1) {
                Text(labels.getValue(groups.keys.single()), style = MaterialTheme.typography.titleMedium)
            }
            holder.SaveableStateProvider(name ?: "") {
                val model = remember(lines, dataForRatings, dataForTimedNotes, areSubstanceHeightsIndependent) {
                    AllTimelinesModel(lines, dataForRatings, dataForTimedNotes, areSubstanceHeightsIndependent)
                }
                InteractiveTimeline(model, true, TimeDisplayOption.REGULAR, modifier,
                    focusStart = lines.minOfOrNull { it.startTime } ?: model.startTime,
                    onExpand = onExpand?.let { expand -> { expand(name) } })
                if (model.referenceTimelines.isNotEmpty()) {
                    Text(com.isaakhanimann.journal.localization.i18n("curve_relative_note"),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    } else {
        val model = remember(effectTimelines, dataForRatings, dataForTimedNotes, areSubstanceHeightsIndependent) {
            AllTimelinesModel(effectTimelines, dataForRatings, dataForTimedNotes, areSubstanceHeightsIndependent)
        }
        AllTimelines(
            model = model,
            isShowingCurrentTime = true,
            timeDisplayOption = TimeDisplayOption.REGULAR,
            modifier = modifier
        )
    }
}
