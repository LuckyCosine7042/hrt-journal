package org.localjournal.mobile.hrt

import com.isaakhanimann.journal.data.substances.AdministrationRoute
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.expm1
import kotlin.math.ln
import kotlin.math.pow

private data class Depot(val fraction: Double, val fast: Double, val slow: Double, val conversion: Double, val formation: Double)
private data class Hormone(val channel: HrtChannel, val mass: Double, val depot: Depot? = null)

private val hormones = mapOf(
    "Estradiol" to Hormone(HrtChannel.Estradiol, 272.38),
    "Estradiol benzoate" to Hormone(HrtChannel.Estradiol, 376.50, Depot(.90, .144, .114, .090, .1092)),
    "Estradiol valerate" to Hormone(HrtChannel.Estradiol, 356.50, Depot(.40, .0216, .0138, .070, .0623)),
    "Estradiol cypionate" to Hormone(HrtChannel.Estradiol, 396.58, Depot(.229164549, .005035046, .004510574, .045, .1173)),
    "Estradiol enanthate" to Hormone(HrtChannel.Estradiol, 384.56, Depot(.05, .0010, .0050, .015, .12)),
    "Estradiol undecylate" to Hormone(HrtChannel.Estradiol, 440.66, Depot(.08, .0060, .0022, .012, .040)),
    "Testosterone" to Hormone(HrtChannel.Testosterone, 288.42),
    "Testosterone cypionate" to Hormone(HrtChannel.Testosterone, 412.60, Depot(.35, .025, .005, .20, .043)),
    "Testosterone enanthate" to Hormone(HrtChannel.Testosterone, 400.59, Depot(.40, .035, .008, .20, .043)),
    "Testosterone undecanoate" to Hormone(HrtChannel.Testosterone, 456.70, Depot(1.0, ln(2.0) / 1200, 0.0, .036, .043)),
    "Cyproterone acetate" to Hormone(HrtChannel.Cyproterone, 1.0),
)

internal val modeledEstradiolEsters = hormones.filter { (_, hormone) ->
    hormone.channel == HrtChannel.Estradiol && hormone.depot != null
}.keys

internal fun canIdentifyHrtInjection(name: String?, route: AdministrationRoute?): Boolean =
    name == "Estradiol" && route == AdministrationRoute.INTRAMUSCULAR

internal fun injectionModelNotice(name: String?, route: AdministrationRoute?): String? {
    if (route != AdministrationRoute.INTRAMUSCULAR && route != AdministrationRoute.SUBCUTANEOUS) return null
    if (name == "Estradiol") return "hrt_injection_form_missing"
    if (route == AdministrationRoute.SUBCUTANEOUS && hormones[name]?.channel == HrtChannel.Estradiol) return "hrt_sc_e2_note"
    return null
}

internal fun HrtDose.isRecentEstradiolInjection(now: Long): Boolean =
    name in modeledEstradiolEsters && route == AdministrationRoute.INTRAMUSCULAR &&
        massMg != null && time in (now - HRT_DAY_MS)..now

private const val HOUR_MS = 3_600_000.0
internal const val HRT_DAY_MS = 86_400_000L

private fun absorb(time: Double, input: Double, clearance: Double): Double {
    val difference = abs(input - clearance)
    val decay = exp(-minOf(input, clearance) * time)
    return if (difference < 1e-9) input * time * decay
    else input * decay * -expm1(-difference * time) / difference
}

private fun conversionCurve(input: Double, intermediate: Double, output: Double): (Double) -> Double {
    val rates = doubleArrayOf(input, intermediate, output).sorted()
    val (a, b, c) = rates
    // Taking the derivative at a repeated rate avoids division by a near-zero difference.
    val width = c - a
    val squaredWidth = width.pow(2)
    val amplitude = input * intermediate
    return { time ->
        val divided = when {
            width < 1e-8 -> 0.5 * time * time * exp(-b * time)
            b - a < 1e-8 -> (exp(-c * time) - exp(-a * time) * (1 - time * width)) / squaredWidth
            c - b < 1e-8 -> (exp(-a * time) - exp(-c * time) * (1 + time * width)) / squaredWidth
            else -> {
                fun difference(low: Double, high: Double) =
                    exp(-low * time) * expm1(-(high - low) * time) / (high - low)
                (difference(b, c) - difference(a, b)) / width
            }
        }
        (amplitude * divided).coerceAtLeast(0.0)
    }
}

private fun sublingualFraction(minutes: Int): Double {
    val times = listOf(0, 2, 5, 10, 15)
    val fractions = listOf(0.0, 0.01, 0.04, 0.11, 0.18)
    val m = minutes.coerceIn(1, 60)
    val right = times.indexOfFirst { it >= m }
    if (right > 0) {
        val fraction = (m - times[right - 1]).toDouble() / (times[right] - times[right - 1])
        return fractions[right - 1] + fraction * (fractions[right] - fractions[right - 1])
    }
    fun theta(t: Double) = 0.5 * -expm1(-3.6 * t / 60) * -expm1(-ln(2.0) * t / 5)
    return (0.18 * theta(m.toDouble()) / theta(15.0)).coerceAtMost(1.0)
}

internal class HrtModel(doses: List<HrtDose>, private val weight: Double, parameters: HrtParameters) {
    private data class Event(val start: Long, val channel: HrtChannel, val amountAfterHours: (Double) -> Double)

    private val events = doses.mapNotNull { event(it, parameters) }
    private val eventsByChannel = events.groupBy { it.channel }.mapValues { (_, group) -> group.sortedBy { it.start } }
    val modeledCount: Int get() = events.size

    fun concentration(time: Long, channel: HrtChannel): Double? {
        if (!weight.isFinite() || weight <= 0.0) return null
        val group = eventsByChannel[channel] ?: return null
        if (group.first().start > time) return null
        val factor = when (channel) {
            HrtChannel.Estradiol -> 1_000_000.0 / (2.0 * weight)
            HrtChannel.Testosterone -> 100_000.0 / weight
            HrtChannel.Cyproterone -> 1_000.0 / (14.0 * weight)
        }
        var total = 0.0
        for (event in group) {
            if (event.start > time) break
            total += event.amountAfterHours((time - event.start) / HOUR_MS)
        }
        return (factor * total).takeIf { it.isFinite() }
    }

    // These are software model defaults from Oyama's documentation, not individual clinical parameters.
    private fun event(dose: HrtDose, p: HrtParameters): Event? {
        if (!dose.isValid) return null
        val hormone = hormones[dose.name] ?: return null
        val e2 = hormone.channel == HrtChannel.Estradiol
        val t = hormone.channel == HrtChannel.Testosterone
        val parentFraction = when (hormone.channel) {
            HrtChannel.Estradiol -> 272.38 / hormone.mass
            HrtChannel.Testosterone -> 288.42 / hormone.mass
            HrtChannel.Cyproterone -> 1.0
        }
        val clear = if (e2) 0.41 * p.estradiolClearanceMultiplier else 0.5 * p.testosteroneClearanceMultiplier
        val mg = dose.massMg
        val curve: (Double) -> Double = when (dose.route) {
            AdministrationRoute.INTRAMUSCULAR, AdministrationRoute.SUBCUTANEOUS -> {
                val amount = mg ?: return null
                // A generic journal entry does not identify an injectable preparation or its depot.
                val depot = hormone.depot ?: return null
                val sc = dose.route == AdministrationRoute.SUBCUTANEOUS
                if (sc && !t) return null
                val rateFactor = if (sc) 0.5 else 1.0
                val elimination = if (e2) 0.041 * p.estradiolClearanceMultiplier else 0.035 * p.testosteroneClearanceMultiplier
                val fastCurve = conversionCurve(depot.fast * rateFactor, depot.conversion, elimination)
                val slowCurve = if (depot.slow == 0.0) null
                    else conversionCurve(depot.slow * rateFactor, depot.conversion, elimination)
                val scale = amount * parentFraction * depot.formation
                val depotCurve: (Double) -> Double = { h ->
                    val fast = depot.fraction * fastCurve(h)
                    val slow = (1.0 - depot.fraction) * (slowCurve?.invoke(h) ?: 0.0)
                    scale * (fast + slow)
                }
                depotCurve
            }
            AdministrationRoute.ORAL, AdministrationRoute.SUBLINGUAL -> {
                val amount = mg ?: return null
                val isValerate = dose.name == "Estradiol valerate"
                if (hormone.channel == HrtChannel.Cyproterone && dose.route == AdministrationRoute.ORAL) {
                    val tail = ln(2.0) / 43.9
                    { h -> amount * .88 * (5.2786 * absorb(h, .5, .25) + (14.0 / (0.0035 * 60.0) - 5.2786 / .25) * tail * absorb(h, .5, tail)) }
                } else if (dose.name == "Estradiol" || isValerate) {
                    val theta = if (dose.route == AdministrationRoute.SUBLINGUAL) sublingualFraction(p.sublingualMinutes) else 0.0
                    val oralCurve = if (isValerate) { h: Double -> absorb(h, .05, clear) }
                    else conversionCurve(.32, ln(2.0) / 14.36, clear)
                    val mucosalCurve = if (theta == 0.0) null else if (isValerate) conversionCurve(1.8, .070, clear)
                    else { h: Double -> absorb(h, 1.8, 1.2 * p.estradiolClearanceMultiplier) }
                    val intakeCurve: (Double) -> Double = { h ->
                        val oral = oralCurve(h)
                        val mucosal = mucosalCurve?.invoke(h) ?: 0.0
                        amount * parentFraction * ((1 - theta) * .03 * oral + theta * mucosal)
                    }
                    intakeCurve
                } else return null
            }
            AdministrationRoute.TRANSDERMAL -> {
                if (dose.name != "Estradiol" && dose.name != "Testosterone") return null
                if (dose.patchRate) {
                    val wear = ((dose.end ?: return null) - dose.time) / HOUR_MS
                    val deliveryMgPerHour = dose.amount / 24_000.0
                    { h ->
                        deliveryMgPerHour / clear * -expm1(-clear * minOf(h, wear)) *
                            exp(-clear * (h - wear).coerceAtLeast(0.0))
                    }
                } else {
                    val amount = mg ?: return null
                    { h -> amount * (if (t) 0.1 else 0.05) * absorb(h, if (t) 0.05 else 0.0193, clear) }
                }
            }
            else -> return null
        }
        return Event(dose.time, hormone.channel, curve)
    }
}

/** A transparent single-scale E2 calibration, using the median of measured/model ratios. */
internal fun hrtCalibration(model: HrtModel, labs: List<HrtLab>): Double? {
    val ratios = labs.filter { it.channel == HrtChannel.Estradiol }.groupBy { it.time }.values.mapNotNull { samples ->
        // Reimporting the same blood draw must not turn one observation into two.
        val lab = samples.first()
        if (samples.any { it.concentration() != lab.concentration() }) return@mapNotNull null
        val measured = lab.concentration() ?: return@mapNotNull null
        val estimate = model.concentration(lab.time, lab.channel)?.takeIf { it >= 1.0 } ?: return@mapNotNull null
        (measured / estimate).takeIf { it in 0.01..100.0 }
    }.sorted().toList()
    if (ratios.size < 2) return null
    return (ratios[ratios.size / 2] + ratios[(ratios.size - 1) / 2]) / 2.0
}
