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

package com.isaakhanimann.journal.ui.tabs.journal.experience.models

import com.isaakhanimann.journal.data.room.experiences.relations.IngestionWithCompanionAndCustomUnit
import com.isaakhanimann.journal.data.substances.classes.roa.RoaKineticCurve
import com.isaakhanimann.journal.data.substances.classes.roa.RoaDose
import com.isaakhanimann.journal.data.substances.classes.roa.RoaDuration
import com.isaakhanimann.journal.data.substances.classes.roa.RoaKineticReference

data class IngestionElement(
    val ingestionWithCompanionAndCustomUnit: IngestionWithCompanionAndCustomUnit,
    val roaDuration: RoaDuration?,
    val roaDose: RoaDose? = null,
    val numDots: Int?,
    val kineticReference: RoaKineticReference? = null,
    val displayName: String = ingestionWithCompanionAndCustomUnit.ingestion.substanceName
) {
    internal val curveForTimeline by lazy {
        val ingestion = ingestionWithCompanionAndCustomUnit.ingestion
        if (roaDuration != null || ingestion.endTime != null || (ingestion.dose ?: 1.0) <= 0.0) return@lazy null
        kineticReference?.curve ?: ingestionWithCompanionAndCustomUnit.customSubstance?.let {
            val half = it.halfLifeHours ?: return@let null
            val peak = it.peakHours ?: return@let null
            RoaKineticCurve.fromTiming(peak, half, 0.0)
        }
    }
}
