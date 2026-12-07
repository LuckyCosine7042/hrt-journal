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

package com.isaakhanimann.journal.ui.tabs.journal.experience.timeline.drawables

import com.isaakhanimann.journal.ui.utils.TimeFormat
import com.isaakhanimann.journal.ui.utils.getStringOfPattern
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.time.format.DateTimeFormatter
import kotlin.math.ceil

private val subhourTickSeconds = longArrayOf(1, 2, 5, 10, 15, 30, 60, 120, 300, 600, 900, 1800, 3600)
private val wholeHourTicks = longArrayOf(1, 2, 3, 4, 6, 8, 12, 24, 48, 72, 120, 168, 240, 336, 720, 1440, 2160, 4320, 8760)

data class AxisDrawable(
    val startTime: Instant,
    val widthInSeconds: Float
) {
    val useDates: Boolean get() = widthInSeconds > 24 * 3600

    fun formatDateAndTime(time: Instant): String =
        DateTimeFormatter.ofPattern("M/d HH:mm").withZone(ZoneId.systemDefault()).format(time)

    fun getFullHours(
        pixelsPerSec: Float,
        widthInPixels: Float,
        minLabelSpacingPixels: Float = when {
            widthInSeconds < 3 * 3600 -> widthInPixels / 5
            useDates -> 125f
            else -> 80f
        }
    ): List<FullHour> {
        if (widthInPixels <= 0f || pixelsPerSec <= 0f) return emptyList()
        val desiredSeconds = widthInSeconds / (widthInPixels / minLabelSpacingPixels).coerceAtLeast(1f)
        if (widthInSeconds < 3 * 3600) {
            val step = subhourTickSeconds.firstOrNull { it >= desiredSeconds } ?: subhourTickSeconds.last()
            val first = (Math.floorDiv(startTime.epochSecond, step) + 1) * step
            val formatter = DateTimeFormatter.ofPattern(if (step < 60) "HH:mm:ss" else "HH:mm")
                .withZone(ZoneId.systemDefault())
            return (first..startTime.epochSecond + widthInSeconds.toLong() step step).map { sec ->
                FullHour((sec - startTime.epochSecond) * pixelsPerSec, formatter.format(Instant.ofEpochSecond(sec)))
            }
        }
        val desiredHours = desiredSeconds / 3600
        val stepSize = wholeHourTicks.firstOrNull { it >= desiredHours } ?: ceil(desiredHours).toLong()
        val dates = getInstantsBetween(
            startTime = startTime,
            endTime = startTime.plusSeconds(widthInSeconds.toLong()),
            stepSizeInHours = stepSize
        )
        return dates.map {
            val distanceInSec = Duration.between(startTime, it).seconds
            FullHour(
                distanceFromStart = distanceInSec * pixelsPerSec,
                label = if (useDates) {
                    if (stepSize < 24) formatDateAndTime(it)
                    else DateTimeFormatter.ofPattern("M/d").withZone(ZoneId.systemDefault()).format(it)
                } else {
                    it.getStringOfPattern(TimeFormat.hourPattern)
                }
            )
        }
    }

    companion object {
        fun getInstantsBetween(startTime: Instant, endTime: Instant, stepSizeInHours: Long): List<Instant> {
            val firstDate = startTime.nearestFullHourInTheFuture()
            val fullHours: MutableList<Instant> = mutableListOf()
            var checkTime = firstDate
            while (checkTime.isBefore(endTime)) {
                fullHours.add(checkTime)
                checkTime = checkTime.plus(stepSizeInHours, ChronoUnit.HOURS)
            }
            return fullHours.toList()
        }
    }
}

fun Instant.nearestFullHourInTheFuture(): Instant {
    val oneHourInFuture = this.plus(1, ChronoUnit.HOURS)
    val dateTime = oneHourInFuture.atZone(ZoneId.systemDefault())
    val seconds = dateTime.second
    val minutes = dateTime.minute
    val newDateTime = dateTime.minusMinutes(minutes.toLong()).minusSeconds(seconds.toLong())
    return newDateTime.toInstant()
}


data class FullHour(
    val distanceFromStart: Float,
    val label: String
)
/** Keep labels on their actual tick positions and skip any that would clip or collide. */
internal fun fitAxisLabels(
    ticks: List<FullHour>,
    width: Float,
    spacing: Float,
    measureText: (String) -> Float,
): List<FullHour> {
    var rightEdge = -spacing
    return ticks.filter { tick ->
        val halfWidth = measureText(tick.label) / 2f
        val left = tick.distanceFromStart - halfWidth
        val right = tick.distanceFromStart + halfWidth
        if (left < 0f || right > width || left < rightEdge + spacing) {
            false
        } else {
            rightEdge = right
            true
        }
    }
}
