package com.isaakhanimann.journal.data.substances.classes.roa

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.expm1
import kotlin.math.ln
import kotlin.math.ln1p

/** Reference concentration after one dose, expressed as a fraction of that model's peak. */
@ConsistentCopyVisibility
data class RoaKineticCurve private constructor(val points: List<Point>) {
    data class Point(val seconds: Float, val fractionOfPeak: Float)

    companion object {
        // Descriptive gamma-variate fit when first-order absorption cannot reproduce both inputs.
        fun fromPeakAndTail(peakHours: Double, halfLifeHours: Double): RoaKineticCurve? {
            val elimination = ln(2.0) / halfLifeHours
            if (!validRate(elimination) || !peakHours.isFinite() || peakHours <= 0.0) return null
            return sample(0.0, elimination) { time ->
                exp(elimination * (peakHours * ln(time / peakHours) - time + peakHours))
            }
        }

        fun fromTiming(peakHours: Double, halfLifeHours: Double, lagHours: Double): RoaKineticCurve? {
            if (!lagHours.isFinite() || lagHours < 0.0 || peakHours <= lagHours) return null
            val elimination = ln(2.0) / halfLifeHours
            val timeToPeak = peakHours - lagHours
            val target = elimination * timeToPeak
            // Solve ln(ka/ke)/(ka/ke - 1) = ke * (Tmax - Tlag).
            // Fit a faster absorption rate so the reported terminal half-life stays in the tail.
            if (!target.isFinite() || target <= 0.0 || target >= 1.0) return null
            var low = 0.0
            var high = 1.0
            while (ln1p(high) / high > target && high < 1e9) high *= 2.0
            if (ln1p(high) / high > target) return null
            repeat(50) {
                val mid = (low + high) / 2.0
                if (ln1p(mid) / mid > target) low = mid else high = mid
            }
            val absorption = elimination * (1.0 + (low + high) / 2.0)
            return sample(lagHours, elimination) { bateman(it, absorption, elimination) }
        }

        fun fromRates(absorption: Double, elimination: Double): RoaKineticCurve? {
            if (!validRate(absorption) || !validRate(elimination)) return null
            return sample(0.0, minOf(absorption, elimination)) { bateman(it, absorption, elimination) }
        }

        fun fromDepot(
            fastFraction: Double, fast: Double, slow: Double, conversion: Double, elimination: Double
        ): RoaKineticCurve? {
            if (fastFraction !in 0.0..1.0 || !listOf(fast, slow, conversion, elimination).all(::validRate)) return null
            if (listOf(fast, slow).any { abs(it - conversion) < 1e-8 || abs(it - elimination) < 1e-8 } ||
                abs(conversion - elimination) < 1e-8
            ) return null
            return sample(0.0, minOf(fast, slow, conversion, elimination)) { time ->
                fastFraction * sequential(time, fast, conversion, elimination) +
                    (1.0 - fastFraction) * sequential(time, slow, conversion, elimination)
            }
        }

        private fun validRate(rate: Double) = rate.isFinite() && rate > 0.0

        private fun bateman(t: Double, absorption: Double, elimination: Double): Double {
            val difference = abs(absorption - elimination)
            val slowest = minOf(absorption, elimination)
            if (difference == 0.0) return absorption * t * exp(-slowest * t)
            return absorption * exp(-slowest * t) * (-expm1(-difference * t)) / difference
        }

        private fun sequential(t: Double, depot: Double, conversion: Double, elimination: Double): Double =
            depot * conversion * (
                exp(-depot * t) / ((depot - conversion) * (depot - elimination)) +
                    exp(-conversion * t) / ((conversion - depot) * (conversion - elimination)) +
                    exp(-elimination * t) / ((elimination - depot) * (elimination - conversion))
                )

        private fun sample(lagHours: Double, slowestRate: Double, amount: (Double) -> Double): RoaKineticCurve? {
            val spanHours = 7.0 * ln(2.0) / slowestRate
            if (!spanHours.isFinite() || spanHours + lagHours > 8760.0) return null
            val samples = (0..256).map { step ->
                val fraction = step / 256.0
                val time = spanHours * fraction * fraction
                (time + lagHours) * 3600.0 to if (step == 0) 0.0 else amount(time).coerceAtLeast(0.0)
            }
            val peak = samples.maxOf { it.second }
            if (!peak.isFinite() || peak <= 0.0) return null
            val points = samples.map { (seconds, value) -> Point(seconds.toFloat(), (value / peak).toFloat()) }
            return RoaKineticCurve(if (lagHours > 0.0) listOf(Point(0f, 0f)) + points else points)
        }
    }
}
