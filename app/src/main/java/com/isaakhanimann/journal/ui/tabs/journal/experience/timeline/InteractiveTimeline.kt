package com.isaakhanimann.journal.ui.tabs.journal.experience.timeline

import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.NavigateBefore
import androidx.compose.material.icons.automirrored.filled.NavigateNext
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.isaakhanimann.journal.localization.i18n
import com.isaakhanimann.journal.ui.tabs.journal.experience.components.TimeDisplayOption
import com.isaakhanimann.journal.ui.utils.TimeFormat
import com.isaakhanimann.journal.ui.utils.getStringOfPattern
import java.time.Duration
import java.time.Instant

internal data class TimelineWindow(val offset: Float, val seconds: Float) {
    fun transform(extent: Float, zoom: Float, panFraction: Float, anchor: Float = .5f): TimelineWindow {
        val span = (seconds / zoom).coerceIn(minOf(10f, extent), extent)
        val left = offset + (seconds - span) * anchor.coerceIn(0f, 1f) - panFraction * span
        return TimelineWindow(left.coerceIn(0f, (extent - span).coerceAtLeast(0f)), span)
    }
}

internal fun AllTimelinesModel.fitWindow(focusStart: Instant): Pair<Float, TimelineWindow> {
    val startOffset = Duration.between(startTime, focusStart).seconds.toFloat().coerceAtLeast(0f)
    val fit = ((latestCurveEndInSeconds - startOffset) * 1.04f).coerceAtLeast(60f)
    val lastEvent = Duration.between(startTime, lastRecordedTime).seconds.toFloat()
    val extent = maxOf(startOffset + 2 * fit, lastEvent + 60f)
    val initial = if (groupDrawables.isEmpty() && referenceTimelines.isEmpty()) extent else fit
    return extent to TimelineWindow(startOffset, initial)
}

@Composable
fun InteractiveTimeline(
    model: AllTimelinesModel,
    isShowingCurrentTime: Boolean,
    timeDisplayOption: TimeDisplayOption,
    chartModifier: Modifier = Modifier,
    focusStart: Instant = model.startTime,
    onExpand: (() -> Unit)? = null,
) {
    val (extent, fitted) = remember(model, focusStart) { model.fitWindow(focusStart) }
    val startOffset = fitted.offset
    val initial = fitted.seconds
    var offset by rememberSaveable(model.startTime, focusStart, extent) { mutableFloatStateOf(startOffset) }
    var seconds by rememberSaveable(model.startTime, focusStart, extent) { mutableFloatStateOf(initial) }
    var width by remember { mutableIntStateOf(1) }
    fun change(zoom: Float, pan: Float, anchor: Float = .5f) {
        val next = TimelineWindow(offset, seconds).transform(extent, zoom, pan, anchor)
        offset = next.offset
        seconds = next.seconds
    }
    val gestures = rememberTransformableState { centroid, zoom, pan, _ ->
        change(zoom, pan.x / width.coerceAtLeast(1), centroid.x / width.coerceAtLeast(1))
    }
    val start = model.startTime.plusSeconds(offset.toLong())
    val end = start.plusSeconds(seconds.toLong())
    val timePattern = if (seconds < 300f) "HH:mm:ss" else TimeFormat.timePattern
    val datePattern = "MMM d, $timePattern"
    val sameDay = start.atZone(java.time.ZoneId.systemDefault()).toLocalDate() ==
        end.atZone(java.time.ZoneId.systemDefault()).toLocalDate()
    val endPattern = if (sameDay) timePattern else datePattern
    androidx.compose.material3.Surface(shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${start.getStringOfPattern(datePattern)}  –  ${end.getStringOfPattern(endPattern)}",
                modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface)
                if (onExpand != null) IconButton(onExpand) {
                    Icon(Icons.Default.Fullscreen, i18n("curve_expand"))
                }
            }
            Box(Modifier.onSizeChanged { width = it.width }.transformable(gestures,
                canPan = { pan -> seconds < extent && kotlin.math.abs(pan.x) > kotlin.math.abs(pan.y) })) {
                AllTimelines(model, isShowingCurrentTime, timeDisplayOption, chartModifier, start, seconds)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically) {
                IconButton({ change(1f, .6f) }, enabled = offset > 0f) {
                    Icon(Icons.AutoMirrored.Filled.NavigateBefore, i18n("curve_earlier"))
                }
                IconButton({ change(.5f, 0f) }, enabled = seconds < extent) {
                    Icon(Icons.Default.Remove, i18n("curve_out"))
                }
                TextButton({ offset = startOffset; seconds = initial }) { Text(i18n("curve_fit")) }
                IconButton({ change(2f, 0f) }, enabled = seconds > 10f) {
                    Icon(Icons.Default.Add, i18n("curve_in"))
                }
                IconButton({ change(1f, -.6f) }, enabled = offset + seconds < extent) {
                    Icon(Icons.AutoMirrored.Filled.NavigateNext, i18n("curve_later"))
                }
            }
        }
    }
}
