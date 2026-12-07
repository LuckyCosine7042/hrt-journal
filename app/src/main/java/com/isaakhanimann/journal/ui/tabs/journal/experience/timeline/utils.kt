/*
 * Copyright (c) 2022-2023. Isaak Hanimann.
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

package com.isaakhanimann.journal.ui.tabs.journal.experience.timeline

import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp

val journalCurveWidth = 4.dp

val Density.normalStroke: Stroke
    get() = curveStroke(PathEffect.cornerPathEffect(6.dp.toPx()))

val Density.strokeWidth: Float get() = journalCurveWidth.toPx()

val Density.dottedStroke: Stroke
    get() = curveStroke(
        PathEffect.chainPathEffect(
            outer = PathEffect.dashPathEffect(floatArrayOf(7.dp.toPx(), 9.5.dp.toPx())),
            inner = PathEffect.cornerPathEffect(6.dp.toPx())
        )
    )

private fun Density.curveStroke(effect: PathEffect): Stroke = Stroke(
    width = strokeWidth,
    cap = StrokeCap.Round,
    join = StrokeJoin.Round,
    pathEffect = effect
)

private val ingestionDotRadiusInDp = 4.dp

val Density.ingestionDotRadius: Float get() = ingestionDotRadiusInDp.toPx()


const val shapeAlpha = 0.10f
