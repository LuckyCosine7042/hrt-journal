package org.localjournal.mobile.hrt

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import com.isaakhanimann.journal.ui.theme.LocalJournalMotion
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.isaakhanimann.journal.localization.i18n
import com.isaakhanimann.journal.ui.utils.getStringOfPattern
import java.text.DecimalFormat
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.ensureActive
import kotlin.math.abs

private data class TrendPoint(val time: Long, val baseline: Double?, val trial: Double?)
private data class TrendResult(
    val points: List<TrendPoint>,
    val labs: List<Pair<Long, Double>>,
    val nowValue: Double?,
    val calibration: Double?,
    val supported: Int,
    val exposure: Double,
)

@Composable
internal fun HrtCharts(
    doses: List<HrtDose>, state: HrtState, clock: Long, whatIf: HrtPlan?,
    onWhatIf: () -> Unit, clearWhatIf: () -> Unit, onWeight: () -> Unit
) {
    var channel by rememberSaveable { mutableStateOf(HrtChannel.Estradiol) }
    var days by rememberSaveable { mutableIntStateOf(30) }
    var showFuture by rememberSaveable { mutableStateOf(true) }
    var cursor by rememberSaveable(channel, days) { mutableFloatStateOf(-1f) }
    val now = clock - clock % (5 * 60_000L)
    val weight = state.weightKg
    val from = now - days * HRT_DAY_MS
    val to = now + if (showFuture) 14 * HRT_DAY_MS else 0L
    val samples by produceState<TrendResult?>(null, doses, state, channel, from, to, whatIf) {
        value = null
        value = withContext(Dispatchers.Default) {
            val zone = ZoneId.systemDefault()
            fun List<HrtPlan>.events() = flatMap { plan ->
                plan.occurrences(now + 1, to, zone).map { plan.dose(it) }
            }
            val actual = weight?.let { HrtModel(doses, it, state.parameters) }
            val planned = if (showFuture) state.plans.events() else emptyList()
            val base = if (planned.isEmpty() || weight == null) actual else HrtModel(doses + planned, weight, state.parameters)
            val alternate = if (whatIf == null || weight == null) null else HrtModel(
                doses + (state.plans.filterNot { it.name == whatIf.name && it.route == whatIf.route } + whatIf).events(),
                weight,
                state.parameters
            )
            val calibration = if (channel == HrtChannel.Estradiol && state.parameters.useCalibration && actual != null)
                hrtCalibration(actual, state.labs.filter { it.time <= now }) else null
            fun scaled(level: Double?): Double? = level?.times(calibration ?: 1.0)
            val step = (to - from).toDouble() / 320
            val timeGrid = (0..320).map { from + (it * step).toLong() }.toMutableSet()
            timeGrid += now
            // Add early sampling near dose times so short peaks remain visible on the month chart.
            val peakOffsets = longArrayOf(0, 900_000, 3_600_000, 7_200_000, 21_600_000)
            doses.asSequence().filter { it.time in from..to }.forEach { dose ->
                for (offset in peakOffsets) {
                    val time = dose.time + offset
                    if (time <= to) timeGrid += time
                }
            }
            val points = timeGrid.sorted().map { time ->
                ensureActive()
                TrendPoint(time, scaled(base?.concentration(time, channel)), scaled(alternate?.concentration(time, channel)))
            }
            val exposure = points.zipWithNext().sumOf { (previous, next) ->
                ((previous.baseline ?: 0.0) + (next.baseline ?: 0.0)) / 2 * ((next.time - previous.time) / 3_600_000.0)
            }
            TrendResult(
                points = points,
                labs = state.labs.asSequence().filter { it.channel == channel && it.time in from..to }
                    .mapNotNull { lab -> lab.concentration()?.let { lab.time to it } }.toList(),
                nowValue = scaled(actual?.concentration(now, channel)),
                calibration = calibration,
                supported = actual?.modeledCount ?: 0,
                exposure = exposure
            )
        }
    }

    TrackerCard {
        Text(i18n("hrt_trend"), style = MaterialTheme.typography.titleLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HrtChannel.entries.forEach { item ->
                FilterChip(channel == item, onClick = { channel = item }, label = { Text(item.label) })
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(1, 7, 30, 90).forEach { value ->
                FilterChip(days == value, onClick = { days = value },
                    label = { Text(i18n("hrt_days_short", mapOf("count" to value.toString()))) })
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(showFuture, onClick = { showFuture = !showFuture }, label = { Text(i18n("hrt_forecast")) })
            TextButton(onClick = { showFuture = true; onWhatIf() }) { Text(i18n("hrt_what_if")) }
        }
        if (whatIf != null) TextButton(onClick = clearWhatIf) { Text(i18n("hrt_clear_trial")) }
        Text(i18n("hrt_model_notice"), style = MaterialTheme.typography.bodySmall)
        if (weight == null) {
            Text(i18n("hrt_no_weight"))
            TextButton(onClick = onWeight) { Text(i18n("hrt_weight")) }
        }
        val data = samples
        if (data == null) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
        } else {
            if (data.nowValue != null) {
                Text("${i18n("hrt_now")}: ${displayHrtNumber(data.nowValue)} ${channel.units}",
                    style = MaterialTheme.typography.titleMedium)
            }
            if (data.calibration != null) {
                Text(i18n("hrt_calibration_factor", mapOf("factor" to displayHrtNumber(data.calibration))),
                    style = MaterialTheme.typography.bodySmall)
            }
            if (weight != null && data.supported < doses.size) Text(
                i18n("hrt_unmodeled", mapOf("count" to (doses.size - data.supported).toString())),
                style = MaterialTheme.typography.bodySmall
            )
            if (data.points.any { it.baseline != null || it.trial != null } || data.labs.isNotEmpty()) {
                val selection = if (cursor < 0f) ((now - from).toDouble() / (to - from)).toFloat() else cursor
                val cursorTime = from + ((to - from) * selection).toLong()
                val found = data.points.binarySearchBy(cursorTime) { it.time }
                val index = if (found >= 0) found else (-found - 1).coerceIn(0, data.points.lastIndex)
                val nearest = if (index > 0 && abs(data.points[index - 1].time - cursorTime) < abs(data.points[index].time - cursorTime))
                    index - 1 else index
                val point = data.points[nearest]
                key(channel, days, showFuture) { TrendPlot(data, from, to, now, point.time, channel.units) }
                Text("${hrtDate(point.time)} · ${channel.units}", style = MaterialTheme.typography.labelMedium)
                val pointLabel = point.baseline?.let { "${i18n("hrt_estimate")} ${displayHrtNumber(it)}" }.orEmpty()
                val comparison = point.trial?.let { "${i18n("hrt_what_if")} ${displayHrtNumber(it)}" }.orEmpty()
                Text(listOf(pointLabel, comparison).filter { it.isNotBlank() }.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall)
                val dragLabel = i18n("hrt_chart_cursor")
                Slider(value = selection, onValueChange = { cursor = it }, modifier = Modifier.semantics { contentDescription = dragLabel })
                if (data.exposure > 0.0) Text("AUC · ${displayHrtNumber(data.exposure)} ${channel.units}·h", style = MaterialTheme.typography.bodySmall)
                if (data.labs.isNotEmpty()) Text(i18n("hrt_chart_labs"), color = MaterialTheme.colorScheme.tertiary)
            } else {
                Text(i18n("hrt_no_curve"))
            }
        }
    }
}

@Composable
private fun TrendPlot(data: TrendResult, from: Long, to: Long, now: Long, cursor: Long, units: String) {
    val colors = MaterialTheme.colorScheme
    val chartLabel = i18n("hrt_trend")
    val cursorTime = rememberUpdatedState(cursor)
    val marks = remember(data) {
        hrtConcentrationTicks(maxOf(
            data.points.maxOfOrNull { maxOf(it.baseline ?: 0.0, it.trial ?: 0.0) } ?: 0.0,
            data.labs.maxOfOrNull { it.second } ?: 0.0
        ))
    }
    val motion = LocalJournalMotion.current
    val revealed = remember { Animatable(if (motion) 0f else 1f) }
    LaunchedEffect(motion) {
        if (motion) revealed.animateTo(1f, tween(560, easing = LinearOutSlowInEasing))
        else revealed.snapTo(1f)
    }
    val labelStyle = MaterialTheme.typography.labelSmall
    val concentrationLabels = remember(marks) { marks.asReversed().map(::axisLevelLabel) }
    val chartHeight = (192 * LocalDensity.current.fontScale.coerceIn(1f, 1.35f)).dp
    val labelColor = colors.onSurfaceVariant
    Column(Modifier.fillMaxWidth()) {
        Text(units, color = labelColor, style = labelStyle, modifier = Modifier.padding(bottom = 6.dp))
        Row(Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.height(chartHeight).padding(end = 8.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End
            ) {
                concentrationLabels.forEach { label ->
                    Text(label, color = labelColor, style = labelStyle, maxLines = 1)
                }
            }
            BoxWithConstraints(Modifier.weight(1f)) {
                val fontScale = LocalDensity.current.fontScale
                val isShort = to - from <= 25 * 3_600_000L
                val tickCount = when {
                    maxWidth < 180.dp * fontScale -> 2
                    maxWidth < 265.dp * fontScale || isShort -> 3
                    else -> 5
                }
                val dateTicks = remember(from, to, tickCount, isShort) {
                    List(tickCount) { index ->
                        val time = from + (to - from) * index / (tickCount - 1)
                        val instant = Instant.ofEpochMilli(time)
                        instant.getStringOfPattern(if (isShort) "MM/dd\nHH:mm" else "MM/dd")
                    }
                }
                val plot = remember(data, from, to, now, marks, colors, tickCount, labelStyle.lineHeight) {
                    Modifier.drawWithCache {
                        val textPadding = (labelStyle.lineHeight.toPx() / 2).coerceAtMost(size.height / 8)
                        val upper = textPadding
                        val lower = size.height - textPadding
                        val maxValue = marks.last()
                        fun x(time: Long) = ((time - from).toDouble() / (to - from) * size.width).toFloat()
                        fun y(level: Double) = lower - ((lower - upper) * (level / maxValue)).toFloat()
                        fun curve(levelOf: (TrendPoint) -> Double?) = Path().apply {
                            var continuing = false
                            for (point in data.points) {
                                val level = levelOf(point)
                                if (level == null) { continuing = false; continue }
                                if (continuing) lineTo(x(point.time), y(level)) else moveTo(x(point.time), y(level))
                                continuing = true
                            }
                        }
                        val baseline = curve { it.baseline }
                        val comparison = curve { it.trial }
                        val measured = data.labs.map { (time, level) -> Offset(x(time), y(level)) }
                        val stroke = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                        onDrawBehind {
                            marks.forEach { mark ->
                                val gridY = y(mark)
                                drawLine(colors.outlineVariant, Offset(0f, gridY), Offset(size.width, gridY), strokeWidth = 1.dp.toPx())
                            }
                            for (tick in 0 until tickCount) {
                                val gridX = size.width * tick / (tickCount - 1)
                                drawLine(colors.outlineVariant, Offset(gridX, upper), Offset(gridX, lower), strokeWidth = 1.dp.toPx())
                            }
                            if (now in from until to) {
                                drawLine(colors.outline, Offset(x(now), upper), Offset(x(now), lower), strokeWidth = 1.dp.toPx())
                            }
                            clipRect(right = size.width * revealed.value) {
                                drawPath(baseline, colors.primary, style = stroke)
                                drawPath(comparison, colors.secondary, style = stroke)
                                measured.forEach { drawCircle(colors.tertiary, 4.dp.toPx(), it) }
                            }
                            val cursorX = x(cursorTime.value)
                            drawLine(colors.primary.copy(alpha = .5f), Offset(cursorX, upper), Offset(cursorX, lower), strokeWidth = 1.dp.toPx())
                        }
                    }
                }
                Column {
                    Spacer(Modifier.fillMaxWidth().height(chartHeight).then(plot).semantics { contentDescription = chartLabel })
                    Layout(
                        modifier = Modifier.fillMaxWidth(),
                        content = {
                            dateTicks.forEachIndexed { index, label ->
                                val alignment = when (index) {
                                    0 -> TextAlign.Left
                                    dateTicks.lastIndex -> TextAlign.Right
                                    else -> TextAlign.Center
                                }
                                Text(label, style = labelStyle, color = labelColor, textAlign = alignment, maxLines = 2)
                            }
                        }
                    ) { labels, constraints ->
                        val width = constraints.maxWidth
                        val step = width / (labels.size - 1)
                        val labelConstraints = constraints.copy(minWidth = 0, minHeight = 0, maxWidth = step)
                        val placed = labels.map { it.measure(labelConstraints) }
                        layout(width, placed.maxOf { it.height }) {
                            placed.forEachIndexed { index, label ->
                                val center = width * index / (placed.size - 1)
                                label.place((center - label.width / 2).coerceIn(0, width - label.width), 0)
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun axisLevelLabel(level: Double): String =
    if (level > 99_999 || level in Double.MIN_VALUE..0.009999) DecimalFormat("0.##E0").format(level)
    else DecimalFormat("0.###").format(level)
