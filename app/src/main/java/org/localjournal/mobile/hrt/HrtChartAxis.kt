package org.localjournal.mobile.hrt

import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow

private const val Y_INTERVALS = 4

internal fun hrtConcentrationTicks(peak: Double): List<Double> {
    val maximum = peak.takeIf { it.isFinite() && it > 0.0 } ?: 1.0
    val desiredStep = (maximum / Y_INTERVALS * 1.08).coerceAtLeast(1e-6)
    val order = 10.0.pow(floor(log10(desiredStep)))
    val multipliers = listOf(1.0, 2.0, 2.5, 5.0, 10.0)
    val step = multipliers.first { it >= desiredStep / order } * order
    return if ((step * Y_INTERVALS).isFinite()) {
        (0..Y_INTERVALS).map { it * step }
    } else {
        (0..Y_INTERVALS).map { maximum * (it.toDouble() / Y_INTERVALS) }
    }
}
