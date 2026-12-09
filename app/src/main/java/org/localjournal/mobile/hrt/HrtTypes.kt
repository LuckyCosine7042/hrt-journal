package org.localjournal.mobile.hrt

import com.isaakhanimann.journal.data.substances.AdministrationRoute
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

internal const val HRT_IM_EVIDENCE_URL = "https://pmc.ncbi.nlm.nih.gov/articles/PMC11669617/"
internal const val HRT_MODEL_URL =
    "https://github.com/xunxunProjects/Oyama-s-HRT-Tracker/blob/97a19b6dbf7608493eb7c1f557555a2ed0b984bd/Algorithm%20Explanation.md"

@Serializable
internal enum class HrtChannel(val label: String, val units: String) {
    Estradiol("E2", "pg/mL"),
    Testosterone("T", "ng/dL"),
    Cyproterone("CPA", "ng/mL"),
}

@Serializable
internal data class HrtDose(
    val name: String,
    val route: AdministrationRoute,
    val amount: Double,
    val units: String,
    val time: Long,
    val end: Long? = null,
) {
    val massMg: Double?
        get() {
            val multiplier = when (units.trim().lowercase()) {
                "mg" -> 1.0
                "g" -> 1000.0
                "µg", "μg", "ug", "mcg" -> 0.001
                else -> return null
            }
            return (amount * multiplier).takeIf { it.isFinite() && it > 0.0 }
        }

    val patchRate: Boolean get() = units.trim().lowercase() in setOf("µg/day", "μg/day", "ug/day", "mcg/day")
    val isValid: Boolean get() = name.isNotBlank() && amount.isFinite() && amount > 0.0 &&
        time in EARLIEST_TRACKED_TIME..LATEST_TRACKED_TIME && (end == null || end > time && end <= LATEST_TRACKED_TIME) &&
        (!patchRate || route == AdministrationRoute.TRANSDERMAL && end != null)

    companion object {
        private const val EARLIEST_TRACKED_TIME = -2_208_988_800_000L
        private const val LATEST_TRACKED_TIME = 7_258_118_400_000L
    }
}

internal fun injectionMassMg(volumeMl: Double?, strengthMgPerMl: Double?): Double? {
    if (volumeMl == null || !volumeMl.isFinite() || volumeMl <= 0 ||
        strengthMgPerMl == null || !strengthMgPerMl.isFinite() || strengthMgPerMl <= 0) return null
    return java.math.BigDecimal.valueOf(volumeMl).multiply(java.math.BigDecimal.valueOf(strengthMgPerMl)).toDouble().takeIf { it.isFinite() && it > 0 }
}

@Serializable
internal data class HrtLab(
    val id: String,
    val channel: HrtChannel,
    val amount: Double,
    val units: String,
    val time: Long,
) {
    fun concentration(): Double? {
        val hormone = when (channel) {
            HrtChannel.Estradiol -> LabHormone.Estradiol
            HrtChannel.Testosterone -> LabHormone.Testosterone
            HrtChannel.Cyproterone -> null
        }
        val converted = when {
            units == channel.units -> amount
            hormone != null -> {
                val options = hormone.units
                val from = options.firstOrNull { it.label == units } ?: return null
                convertHormone(amount, from, options.first { it.label == channel.units }) ?: return null
            }
            else -> return null
        }
        return converted.takeIf { it.isFinite() && it > 0.0 }
    }
}

@Serializable
internal data class HrtStock(
    val id: String,
    val name: String,
    val amountMg: Double,
    val baselineTime: Long,
    val lowMg: Double,
)

@Serializable
internal data class HrtPlan(
    val id: String,
    val name: String,
    val route: AdministrationRoute,
    val amountMg: Double,
    val startDay: Long,
    val everyDays: Int,
    val minutes: List<Int>,
    val enabled: Boolean = true,
    val alert: Boolean = true,
) {
    fun occurrences(from: Long, to: Long, zone: ZoneId): List<Long> {
        if (!enabled || everyDays !in 1..365 || minutes.isEmpty() || from > to) return emptyList()
        val start = LocalDate.ofEpochDay(startDay)
        val initialDay = maxOf(start, Instant.ofEpochMilli(from).atZone(zone).toLocalDate())
        val lastDay = Instant.ofEpochMilli(to).atZone(zone).toLocalDate()
        if (initialDay > lastDay) return emptyList()
        val offset = ChronoUnit.DAYS.between(start, initialDay)
        val distance = (everyDays - offset % everyDays) % everyDays
        var day = initialDay.plusDays(distance)
        return buildList {
            while (day <= lastDay) {
                minutes.distinct().filter { it in 0..1439 }.sorted().forEach { minute ->
                    val time = day.atTime(minute / 60, minute % 60).atZone(zone).toInstant().toEpochMilli()
                    if (time in from..to) add(time)
                }
                day = day.plusDays(everyDays.toLong())
            }
        }
    }

    fun dose(time: Long) = HrtDose(name, route, amountMg, "mg", time)
}

@Serializable
internal data class HrtParameters(
    val estradiolClearanceMultiplier: Double = 1.0,
    val testosteroneClearanceMultiplier: Double = 1.0,
    val sublingualMinutes: Int = 10,
    val useCalibration: Boolean = false,
)

@Serializable
internal data class HrtState(
    val weightKg: Double? = null,
    val labs: List<HrtLab> = emptyList(),
    val stock: List<HrtStock> = emptyList(),
    val plans: List<HrtPlan> = emptyList(),
    val parameters: HrtParameters = HrtParameters(),
) {
    companion object {
        private val json = Json { ignoreUnknownKeys = true }
        fun read(raw: String?): HrtState = if (raw == null) HrtState() else json.decodeFromString<HrtState>(raw).also { state ->
            require(state.weightKg == null || state.weightKg in 10.0..500.0)
            require(state.parameters.estradiolClearanceMultiplier in 0.1..10.0 &&
                state.parameters.testosteroneClearanceMultiplier in 0.1..10.0 &&
                state.parameters.sublingualMinutes in 1..60)
            require(state.plans.all { it.startDay in -25567L..84006L && it.everyDays in 1..365 &&
                it.amountMg.isFinite() && it.amountMg > 0 && it.minutes.size in 1..8 && it.minutes.all { time -> time in 0..1439 } })
            require(state.stock.all { it.amountMg.isFinite() && it.amountMg >= 0 && it.lowMg.isFinite() && it.lowMg >= 0 })
            require(state.labs.all { it.concentration() != null })
        }
        fun write(state: HrtState): String = json.encodeToString(state)
    }
}

internal fun remainingHrtStock(stock: HrtStock, doses: List<HrtDose>, now: Long): Double =
    (stock.amountMg - doses.asSequence().filter { it.name == stock.name && it.time in stock.baselineTime..now }
        .sumOf { it.massMg ?: 0.0 }).coerceAtLeast(0.0)
