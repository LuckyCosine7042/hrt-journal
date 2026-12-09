package org.localjournal.mobile.hrt

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.sp
import com.isaakhanimann.journal.ui.theme.JournalSegments
import com.isaakhanimann.journal.ui.theme.LocalJournalMotion
import com.isaakhanimann.journal.ui.theme.journalSettleEasing
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import com.isaakhanimann.journal.ui.tabs.journal.experience.timeline.normalStroke
import com.isaakhanimann.journal.ui.tabs.journal.experience.timeline.dottedStroke
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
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
private data class TrendWindow(
    val channel: HrtChannel, val from: Long, val to: Long, val now: Long,
    val days: Int, val showsForecast: Boolean, val includesPlan: Boolean
)

private data class TrendResult(
    val window: TrendWindow,
    val points: List<TrendPoint>,
    val labs: List<Pair<Long, Double>>,
    val calibration: Double?,
    val supported: Int,
    val exposure: Double,
)

@Composable
internal fun HrtCharts(
    doses: List<HrtDose>, state: HrtState, clock: Long, whatIf: HrtPlan?,
    onWhatIf: () -> Unit, clearWhatIf: () -> Unit, onWeight: () -> Unit,
    onIdentifyInjection: () -> Unit, onReference: () -> Unit
) {
    var requestedChannel by rememberSaveable { mutableStateOf(HrtChannel.Estradiol) }
    var days by rememberSaveable { mutableIntStateOf(30) }
    var forecastOverride by rememberSaveable { mutableStateOf<Boolean?>(null) }
    var includePlans by rememberSaveable { mutableStateOf(false) }
    val now = remember(clock, doses, state.labs) {
        val rounded = clock - clock % (5 * 60_000L)
        maxOf(rounded, doses.maxOfOrNull { if (it.time <= clock) it.time else rounded } ?: rounded,
            state.labs.maxOfOrNull { if (it.time <= clock) it.time else rounded } ?: rounded)
    }
    val weight = state.weightKg
    val showFuture = forecastOverride ?: (weight != null && requestedChannel == HrtChannel.Estradiol &&
        doses.any { it.isRecentEstradiolInjection(now) })
    val from = now - days * HRT_DAY_MS
    val to = now + if (showFuture) 14 * HRT_DAY_MS else 0L
    val window = TrendWindow(requestedChannel, from, to, now, days, showFuture, includePlans)
    val samples by produceState<TrendResult?>(null, window, doses, state, whatIf) {
        value = withContext(Dispatchers.Default) {
            val zone = ZoneId.systemDefault()
            fun List<HrtPlan>.events() = flatMap { plan ->
                plan.occurrences(now + 1, to, zone).filterNot { hasHrtPlanDose(plan, it, doses) }.map { plan.dose(it) }
            }
            val actual = weight?.let { HrtModel(doses, it, state.parameters) }
            val activePlans = if (showFuture && includePlans) state.plans else emptyList()
            val planned = activePlans.events()
            val base = if (planned.isEmpty() || weight == null) actual else HrtModel(doses + planned, weight, state.parameters)
            val alternate = if (!showFuture || whatIf == null || weight == null) null else HrtModel(
                doses + (activePlans.filterNot { it.name == whatIf.name && it.route == whatIf.route } + whatIf).events(),
                weight,
                state.parameters
            )
            val calibration = if (requestedChannel == HrtChannel.Estradiol && state.parameters.useCalibration && actual != null)
                hrtCalibration(actual, state.labs.filter { it.time <= now }) else null
            fun scaled(level: Double?): Double? = level?.times(calibration ?: 1.0)
            val step = (to - from).toDouble() / 320
            val timeGrid = (0..320).map { from + (it * step).toLong() }.toMutableSet()
            timeGrid += now
            // Add early sampling near dose times so short peaks remain visible on the month chart.
            val peakOffsets = longArrayOf(0, 900_000, 3_600_000, 7_200_000, 21_600_000)
            (doses + planned).asSequence().filter { it.time in from..to }.forEach { dose ->
                for (offset in peakOffsets) {
                    val time = dose.time + offset
                    if (time <= to) timeGrid += time
                }
            }
            val labs = state.labs.filter { it.channel == requestedChannel && it.time in from..to }
                .mapNotNull { lab -> lab.concentration()?.let { lab.time to it } }.sortedBy { it.first }
            timeGrid += labs.map { it.first }
            val points = timeGrid.sorted().map { time ->
                ensureActive()
                TrendPoint(time, scaled(base?.concentration(time, requestedChannel)), scaled(alternate?.concentration(time, requestedChannel)))
            }
            val exposure = points.zipWithNext().sumOf { (previous, next) ->
                ((previous.baseline ?: 0.0) + (next.baseline ?: 0.0)) / 2 * ((next.time - previous.time) / 3_600_000.0)
            }
            TrendResult(
                window = window,
                points = points,
                labs = labs,
                calibration = calibration,
                supported = actual?.modeledCount ?: 0,
                exposure = exposure
            )
        }
    }

    var details by rememberSaveable { mutableStateOf(false) }
    val data = samples
    val shownWindow = data?.window ?: window
    val channel = shownWindow.channel
    val chartStart = shownWindow.from
    val chartEnd = shownWindow.to
    val chartNow = shownWindow.now
    var cursor by rememberSaveable(channel, shownWindow.days, shownWindow.showsForecast) { mutableFloatStateOf(-1f) }
    val motion = LocalJournalMotion.current
    val plotOpacity = remember { Animatable(1f) }
    LaunchedEffect(data?.window?.channel, data?.window?.days, data?.window?.showsForecast, motion) {
        if (motion && data != null) {
            plotOpacity.snapTo(.84f)
            plotOpacity.animateTo(1f, tween(270, easing = journalSettleEasing))
        } else {
            plotOpacity.snapTo(1f)
        }
    }
    val palette = MaterialTheme.colorScheme
    val accent = palette.primary
    val channelName = i18n(when (channel) {
        HrtChannel.Estradiol -> "trend_e2"
        HrtChannel.Testosterone -> "trend_t"
        HrtChannel.Cyproterone -> "trend_cpa"
    })
    val hasModel = remember(data) { data?.points?.any { it.baseline != null || it.trial != null } == true }
    val target = if (cursor < 0f) chartNow else chartStart + ((chartEnd - chartStart) * cursor.toDouble()).toLong()
    // Snap to real observations for lab-only charts. An unmeasured timestamp has no lab value.
    val lab = data?.labs?.minByOrNull { abs(it.first - target) }
    val snapDistance = (chartEnd - chartStart) / 65
    val selectedLab = lab?.takeIf { !hasModel || (cursor >= 0f && abs(it.first - target) <= snapDistance) }
    val point = data?.points?.let { points ->
        val t = selectedLab?.first ?: target
        val found = points.binarySearchBy(t) { it.time }
        if (found >= 0) points[found] else {
            val right = (-found - 1).coerceIn(points.indices)
            listOf(points[right], points[(right - 1).coerceAtLeast(0)]).minBy { abs(it.time - t) }
        }
    }
    val selectedTime = selectedLab?.first ?: point?.time ?: target
    val selection = ((selectedTime - chartStart).toDouble() / (chartEnd - chartStart)).toFloat().coerceIn(0f, 1f)
    val value = selectedLab?.second ?: point?.baseline
    val source = i18n(when {
        selectedLab != null -> "trend_measured"
        selectedTime > chartNow -> "hrt_projected"
        cursor < 0f -> "hrt_now"
        else -> "hrt_estimate"
    })
    val readout = value?.let { displayHrtNumber(it) } ?: "—"
    val selectionText = "$channelName · $source · $readout ${channel.units} · ${hrtDate(selectedTime)}"
    Surface(shape = MaterialTheme.shapes.extraLarge, color = palette.surfaceContainerLow) {
        Column(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(
            accent.copy(alpha = .08f), Color.Transparent))).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(i18n("hrt_trend"), style = MaterialTheme.typography.headlineSmall)
            JournalSegments(HrtChannel.entries.map { it.label }, requestedChannel.ordinal) {
                requestedChannel = HrtChannel.entries[it]
            }
            Text("$channelName · $source", style = MaterialTheme.typography.labelLarge, color = palette.onSurfaceVariant)
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(readout, style = MaterialTheme.typography.displaySmall, color = accent)
                Text(channel.units, Modifier.padding(bottom = 5.dp), style = MaterialTheme.typography.titleMedium)
            }
            Text(if (value != null || point?.trial != null) hrtDate(selectedTime) else " ",
                style = MaterialTheme.typography.bodyMedium)
            if (selectedLab == null && value != null) {
                data?.calibration?.let {
                    Text(i18n("hrt_calibration_factor", mapOf("factor" to displayHrtNumber(it))) +
                        " · " + i18n("hrt_unscaled") + " ${displayHrtNumber(value / it)} ${channel.units}")
                }
            }
            if (channel == HrtChannel.Estradiol) {
                val notices = remember(doses, chartEnd) {
                    doses.filter { it.time <= chartEnd }.mapNotNull { injectionModelNotice(it.name, it.route) }.distinct()
                }
                notices.forEach { Text(i18n(it), style = MaterialTheme.typography.bodyMedium) }
                if (doses.any { canIdentifyHrtInjection(it.name, it.route) && it.time <= chartEnd }) {
                    TextButton(onClick = onIdentifyInjection) { Text(i18n("hrt_confirm_ester")) }
                }
            }
            if (weight == null) {
                Text(i18n("hrt_no_weight"), style = MaterialTheme.typography.bodyMedium)
                TextButton(onClick = onWeight) { Text(i18n("hrt_weight")) }
            }
            FilterChip(showFuture, { forecastOverride = !showFuture }, label = { Text(i18n("hrt_forecast")) })
            if (shownWindow.showsForecast) {
                Text(i18n(if (shownWindow.includesPlan) "hrt_projected_plan" else "hrt_projected_recorded"),
                    style = MaterialTheme.typography.bodySmall)
            }
            val plotHeight = (170 * LocalDensity.current.fontScale.coerceIn(1f, 1.35f)).dp
            Box(Modifier.fillMaxWidth().heightIn(min = plotHeight + 46.dp).graphicsLayer { alpha = plotOpacity.value },
                contentAlignment = Alignment.Center) {
                if (data == null) CircularProgressIndicator(Modifier.size(24.dp))
                else if (hasModel || data.labs.isNotEmpty()) {
                    TrendPlot(data, chartStart, chartEnd, chartNow, selectedTime, channel.units,
                        selection, selectionText, plotHeight) { cursor = it }
                } else Text(i18n("hrt_no_curve"), color = palette.onSurfaceVariant, textAlign = TextAlign.Center)
            }
            val windows = listOf(1, 7, 30, 90)
            JournalSegments(windows.map { i18n("hrt_days_short", mapOf("count" to it.toString())) },
                windows.indexOf(days)) { days = windows[it] }
            if (data != null && (hasModel || data.labs.isNotEmpty())) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (hasModel) Text("━  " + i18n("hrt_estimate"), color = accent, style = MaterialTheme.typography.labelLarge)
                    if (data.points.any { it.trial != null }) Text("┄  " + i18n("hrt_what_if"), color = palette.secondary,
                        style = MaterialTheme.typography.labelLarge)
                    if (data.labs.isNotEmpty()) Text("●  " + i18n("trend_measured"), color = palette.tertiary,
                        style = MaterialTheme.typography.labelLarge)
                }
                if (selectedLab != null && point?.baseline != null)
                    Text("${i18n("hrt_estimate")}  ${displayHrtNumber(point.baseline)} ${channel.units}")
                point?.trial?.let { Text("${i18n("hrt_what_if")}  ${displayHrtNumber(it)} ${channel.units}") }
            }
            Text(i18n("hrt_model_notice"), style = MaterialTheme.typography.bodySmall)
            HorizontalDivider()
            TextButton(onClick = { details = !details }) {
                Text(i18n("trend_controls") + if (details) "  ▴" else "  ▾")
            }
            if (details) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (showFuture) FilterChip(includePlans, { includePlans = !includePlans },
                        label = { Text(i18n("hrt_include_plans")) })
                    TextButton(onClick = { forecastOverride = true; onWhatIf() }) { Text(i18n("hrt_what_if")) }
                    if (whatIf != null) TextButton(onClick = clearWhatIf) { Text(i18n("hrt_clear_trial")) }
                }
                if (data != null && weight != null && data.supported < doses.size)
                    Text(i18n("hrt_unmodeled", mapOf("count" to (doses.size - data.supported).toString())))
                if (channel == HrtChannel.Estradiol) {
                    Text(i18n("hrt_im_evidence"), style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = onReference) { Text(i18n("hrt_im_reference")) }
                }
                if (data != null && data.exposure > 0.0)
                    Text("${i18n("hrt_auc_label")} · ${displayHrtNumber(data.exposure)} ${channel.units}·h")
            }
        }
    }
}

@Composable
private fun TrendPlot(data: TrendResult, from: Long, to: Long, now: Long, cursor: Long, units: String, selection: Float,
    description: String, chartHeight: androidx.compose.ui.unit.Dp, onSelect: (Float) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val chartLabel = i18n("hrt_trend")
    val cursorTime = rememberUpdatedState(cursor)
    val marks = remember(data) {
        hrtConcentrationTicks(maxOf(
            data.points.maxOfOrNull { maxOf(it.baseline ?: 0.0, it.trial ?: 0.0) } ?: 0.0,
            data.labs.maxOfOrNull { it.second } ?: 0.0
        ))
    }
    val labelStyle = MaterialTheme.typography.labelMedium
    val concentrationLabels = remember(marks) { marks.asReversed().map(::axisLevelLabel) }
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
                        fun curve(points: List<TrendPoint>, levelOf: (TrendPoint) -> Double?) = Path().apply {
                            var continuing = false
                            for (point in points) {
                                val level = levelOf(point)
                                if (level == null) { continuing = false; continue }
                                if (continuing) lineTo(x(point.time), y(level)) else moveTo(x(point.time), y(level))
                                continuing = true
                            }
                        }
                        val baseline = curve(data.points.takeWhile { it.time <= now }) { it.baseline }
                        val projected = curve(data.points.dropWhile { it.time < now }) { it.baseline }
                        val comparison = curve(data.points) { it.trial }
                        val comparisonStroke = dottedStroke
                        val forecastFill = colors.primary.copy(alpha = .05f)
                        val measured = data.labs.map { (time, level) -> Offset(x(time), y(level)) }
                        val stroke = normalStroke
                        onDrawBehind {
                            marks.forEach { mark ->
                                val gridY = y(mark)
                                drawLine(colors.outlineVariant, Offset(0f, gridY), Offset(size.width, gridY), strokeWidth = 1.dp.toPx())
                            }
                            if (now in from until to) {
                                drawRect(forecastFill, Offset(x(now), upper),
                                    androidx.compose.ui.geometry.Size(size.width - x(now), lower - upper))
                                drawLine(colors.outline, Offset(x(now), upper), Offset(x(now), lower), strokeWidth = 1.dp.toPx())
                            }
                            drawPath(baseline, colors.primary, style = stroke)
                            drawPath(projected, colors.primary, style = dottedStroke)
                            drawPath(comparison, colors.secondary, style = comparisonStroke)
                            measured.forEach {
                                drawCircle(colors.surface, 5.dp.toPx(), it)
                                drawCircle(colors.tertiary, 3.5.dp.toPx(), it)
                            }
                            val cursorX = x(cursorTime.value)
                            drawLine(colors.primary.copy(alpha = .65f), Offset(cursorX, upper), Offset(cursorX, lower), strokeWidth = 1.dp.toPx())
                            val index = data.points.binarySearchBy(cursorTime.value) { it.time }
                            data.points.getOrNull(index)?.baseline?.let {
                                val center = Offset(cursorX, y(it))
                                drawCircle(colors.primary, 5.dp.toPx(), center)
                                drawCircle(colors.surface, 2.dp.toPx(), center)
                            }
                        }
                    }
                }
                Column {
                    val select by rememberUpdatedState(onSelect)
                    Spacer(Modifier.fillMaxWidth().height(chartHeight).then(plot)
                        .pointerInput(Unit) { detectTapGestures { select((it.x / size.width).coerceIn(0f, 1f)) } }
                        .pointerInput(Unit) { detectHorizontalDragGestures { change, _ ->
                            change.consume()
                            select((change.position.x / size.width).coerceIn(0f, 1f))
                        } }.semantics {
                            contentDescription = chartLabel
                            stateDescription = description
                            progressBarRangeInfo = ProgressBarRangeInfo(selection, 0f..1f)
                            setProgress { onSelect(it.coerceIn(0f, 1f)); true }
                        })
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
