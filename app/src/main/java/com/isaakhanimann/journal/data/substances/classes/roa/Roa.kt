/*
 * Copyright (c) 2022. Isaak Hanimann.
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

package com.isaakhanimann.journal.data.substances.classes.roa

import com.isaakhanimann.journal.data.substances.AdministrationRoute
import com.isaakhanimann.journal.data.substances.ReleaseForm

data class Roa(
    val route: AdministrationRoute,
    val roaDose: RoaDose?,
    val roaDuration: RoaDuration?,
    val bioavailability: Bioavailability?,
    val kinetics: List<RoaKineticReference> = emptyList(),
    val doseLabels: List<RoaDoseLabel> = emptyList(),
    val durationSource: String? = null
)

/** Published timing for a specific formulation; separate from experienced effect duration. */
data class RoaKineticReference(
    val labelKey: String?,
    val source: String,
    val timeToPeak: DurationRange?,
    val halfLife: DurationRange?,
    val curve: RoaKineticCurve? = null,
    val releaseForm: ReleaseForm? = null
)

/** Product-label values have no effect on ingestion strength or dose classification. */
data class RoaDoseLabel(
    val product: String,
    val source: String,
    val unitKey: String,
    val strengths: List<Double>,
    val adultMddInitialMgPerDay: Double?,
    val adultMddInitialUpperMgPerDay: Double?,
    val adultMddUpperMgPerDay: Double?,
)
