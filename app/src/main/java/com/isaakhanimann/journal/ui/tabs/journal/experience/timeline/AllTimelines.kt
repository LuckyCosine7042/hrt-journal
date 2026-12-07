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

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.graphics.graphicsLayer
import com.isaakhanimann.journal.ui.utils.TimeFormat
import com.isaakhanimann.journal.ui.utils.getStringOfPattern
import kotlin.math.abs
import android.graphics.Paint
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.toSize
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.isaakhanimann.journal.data.room.experiences.entities.AdaptiveColor
import com.isaakhanimann.journal.data.room.experiences.entities.ShulginRatingOption
import com.isaakhanimann.journal.ui.tabs.journal.experience.components.DataForOneEffectLine
import com.isaakhanimann.journal.ui.tabs.journal.experience.components.TimeDisplayOption
import com.isaakhanimann.journal.ui.tabs.journal.experience.components.getDurationText
import com.isaakhanimann.journal.ui.tabs.journal.experience.timeline.drawables.AxisDrawable
import com.isaakhanimann.journal.ui.tabs.journal.experience.timeline.drawables.fitAxisLabels
import com.isaakhanimann.journal.ui.tabs.journal.experience.timeline.drawables.TimeRangeDrawable
import com.isaakhanimann.journal.ui.utils.getShortTimeText
import kotlinx.coroutines.delay
import java.time.Duration
import java.time.Instant
import java.time.temporal.ChronoUnit
import kotlin.math.max


@Preview(showBackground = true)
@Composable
fun AllTimelinesPreview(
    @PreviewParameter(
        TimelinesPreviewProvider::class,
    ) dataForEffectLines: List<DataForOneEffectLine>
) {
    AllTimelines(
        model = AllTimelinesModel(
            dataForLines = dataForEffectLines,
            dataForRatings = listOf(
                DataForOneRating(
                    time = Instant.now().minus(3, ChronoUnit.HOURS),
                    option = ShulginRatingOption.MINUS
                ),
                DataForOneRating(
                    time = Instant.now().minus(2, ChronoUnit.HOURS),
                    option = ShulginRatingOption.TWO_PLUS
                ),
                DataForOneRating(
                    time = Instant.now().minus(1, ChronoUnit.HOURS),
                    option = ShulginRatingOption.THREE_PLUS
                ),
                DataForOneRating(
                    time = Instant.now().plus(2, ChronoUnit.HOURS),
                    option = ShulginRatingOption.FOUR_PLUS
                )
            ),
            timedNotes = listOf(
                DataForOneTimedNote(
                    time = Instant.now().minus(30, ChronoUnit.MINUTES),
                    color = AdaptiveColor.PURPLE
                ),
                DataForOneTimedNote(
                    time = Instant.now().plus(30, ChronoUnit.MINUTES),
                    color = AdaptiveColor.BLUE
                ),
            ),
        ),
        isShowingCurrentTime = true,
        timeDisplayOption = TimeDisplayOption.REGULAR,
        modifier = Modifier
            .fillMaxWidth()
            .height(200.dp)
    )
}


@Composable
fun AllTimelines(
    model: AllTimelinesModel,
    isShowingCurrentTime: Boolean,
    timeDisplayOption: TimeDisplayOption,
    modifier: Modifier = Modifier,
    windowStart: Instant? = null,
    windowSeconds: Float? = null,
    onTransform: ((zoom: Float, pan: Float, anchor: Float) -> Unit)? = null,
    prioritizePageScroll: Boolean = false,
) {
    val displayedStart = windowStart ?: model.startTime
    val displayedSeconds = windowSeconds ?: model.widthInSeconds
    val displayedAxis = remember(displayedStart, displayedSeconds) { AxisDrawable(displayedStart, displayedSeconds) }
    val motion = com.isaakhanimann.journal.ui.theme.LocalJournalMotion.current
    val animated = motion && windowStart != null
    val reveal = remember(model, animated) { Animatable(if (animated) 0f else 1f) }
    LaunchedEffect(reveal) {
        if (animated) reveal.animateTo(1f, tween(700, easing = FastOutSlowInEasing))
    }
    val isDarkTheme = isSystemInDarkTheme()
    val density = LocalDensity.current
    val axisLabelSize = MaterialTheme.typography.labelMedium.fontSize
    val axisLabelTextPaint = remember(density, isDarkTheme, axisLabelSize) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color =
                if (isDarkTheme) android.graphics.Color.WHITE else android.graphics.Color.BLACK
            textAlign = Paint.Align.CENTER
            textSize = density.run { axisLabelSize.toPx() }
        }
    }

    val guideColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .65f)
    val dragTimeTextSize = MaterialTheme.typography.titleMedium
    val textMeasurer = rememberTextMeasurer()
    val ratingSize = MaterialTheme.typography.labelLarge.fontSize
    val ratingTextPaint = remember(density, isDarkTheme, ratingSize) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color =
                if (isDarkTheme) android.graphics.Color.WHITE else android.graphics.Color.BLACK
            textAlign = Paint.Align.CENTER
            textSize = density.run { ratingSize.toPx() }
        }
    }
    var currentTime by remember {
        mutableStateOf(Instant.now())
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        currentTime = Instant.now()
    }
    LaunchedEffect(isShowingCurrentTime, displayedSeconds < 300f) {
        while (isShowingCurrentTime) {
            delay(if (displayedSeconds < 300f) 1000L else 15_000L)
            currentTime = Instant.now()
        }
    }
    var dragPoint by remember(displayedStart, displayedSeconds) { mutableStateOf<Offset?>(null) }
    val verticalDistanceFromFinger = LocalDensity.current.run { 60.dp.toPx() }

    val transform by rememberUpdatedState(onTransform)
    val pointing = Modifier.pointerInput(model, prioritizePageScroll) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            var scrubbing = false
            var multitouch = false
            do {
                val event = awaitPointerEvent()
                if (event.changes.any { it.isConsumed }) break
                val active = event.changes.count { it.pressed }
                val finger = event.changes.firstOrNull { it.id == down.id }
                if (active > 1 && transform != null) {
                    multitouch = true
                    dragPoint = null
                    val width = size.width.coerceAtLeast(1)
                    val center = event.calculateCentroid(useCurrent = false)
                    val zoom = event.calculateZoom()
                    if (center.x.isFinite() && zoom.isFinite() && zoom > 0f) {
                        transform?.invoke(zoom, event.calculatePan().x / width, center.x / width)
                    }
                    event.changes.forEach { it.consume() }
                } else if (!multitouch && finger != null) {
                    val travel = finger.position - down.position
                    val horizontal = abs(travel.x)
                    val vertical = abs(travel.y)
                    val slop = viewConfiguration.touchSlop
                    if (!scrubbing && prioritizePageScroll && vertical > slop && horizontal <= vertical * 1.5f) break
                    if (!scrubbing && vertical > slop && vertical > horizontal) break
                    if (horizontal > slop &&
                        (!prioritizePageScroll || horizontal > vertical * 1.5f)
                    ) scrubbing = true
                    if (scrubbing || !finger.pressed) {
                        dragPoint = finger.position
                        finger.consume()
                    }
                }
            } while (event.changes.any { it.pressed })
        }
    }
    Box(modifier.then(pointing)) {
        // Reveal the recorded curve layer by clipping it. Sampling every path again
        // on each reveal frame competes with the date tile's navigation animation.
        Box(Modifier.matchParentSize().drawWithContent {
            val plotHeight = size.height - axisLabelSize.toPx() - 2 * strokeWidth
            if (windowSeconds != null) {
                for (step in 1..4) {
                    val y = strokeWidth + plotHeight * step / 4
                    drawLine(guideColor, Offset(0f, y), Offset(size.width, y), strokeWidth = .7.dp.toPx())
                }
            }
            val offsetSeconds = Duration.between(model.startTime, displayedStart).seconds.toFloat()
            val curveSpan = (model.latestCurveEndInSeconds - offsetSeconds).coerceIn(0f, displayedSeconds)
            val right = if (reveal.value >= 1f) size.width else size.width * (curveSpan / displayedSeconds) * reveal.value
            clipRect(right = right, bottom = (size.height - axisLabelSize.toPx()).coerceAtLeast(0f)) { this@drawWithContent.drawContent() }
        }) {
            Canvas(Modifier.matchParentSize().graphicsLayer()) {
                val pixelsPerSec = size.width / displayedSeconds
                val scrollPixels = Duration.between(model.startTime, displayedStart).seconds * pixelsPerSec
                inset(left = 0f, top = strokeWidth, right = 0f, bottom = axisLabelSize.toPx() + strokeWidth) {
                    val canvasHeightWithVerticalLine = size.height
                    translate(left = -scrollPixels) {
                        model.groupDrawables.forEach { group ->
                            group.drawTimeLine(
                                drawScope = this,
                                canvasHeight = canvasHeightWithVerticalLine,
                                pixelsPerSec = pixelsPerSec,
                                color = group.color.getComposeColor(isDarkTheme),
                                density = density
                            )
                        }
                        model.referenceTimelines.forEach { reference ->
                            reference.draw(this, model.startTime, pixelsPerSec, canvasHeightWithVerticalLine, isDarkTheme)
                        }
                    }
                }
            }
        }
        Canvas(Modifier.matchParentSize().graphicsLayer()) {
            val canvasWithLabelsHeight = size.height
            val canvasWidth = size.width
            val pixelsPerSec = canvasWidth / displayedSeconds
            val scrollPixels = Duration.between(model.startTime, displayedStart).seconds * pixelsPerSec
            inset(left = 0f, top = strokeWidth, right = 0f, bottom = axisLabelSize.toPx() + strokeWidth) {
                val canvasHeightWithVerticalLine = size.height
                clipRect(top = -strokeWidth, bottom = canvasHeightWithVerticalLine + strokeWidth) {
                    translate(left = -scrollPixels) {
                        model.dataForRatings.forEach { dataForOneRating ->
                            drawRating(
                                startTime = model.startTime,
                                ratingTime = dataForOneRating.time,
                                pixelsPerSec = pixelsPerSec,
                                canvasHeightOuter = canvasHeightWithVerticalLine,
                                rating = dataForOneRating.option,
                                textPaint = ratingTextPaint
                            )
                        }
                        model.timedNotes.forEach { dataForOneTimedNote ->
                            drawTimedNote(
                                startTime = model.startTime,
                                noteTime = dataForOneTimedNote.time,
                                color = dataForOneTimedNote.color,
                                pixelsPerSec = pixelsPerSec,
                                canvasHeightOuter = canvasHeightWithVerticalLine,
                                isDarkTheme = isDarkTheme
                            )
                        }
                    }
                }
                if (isShowingCurrentTime) {
                    drawCurrentTime(
                        startTime = displayedStart,
                        timelineWidthInSeconds = displayedSeconds,
                        currentTime = currentTime,
                        pixelsPerSec = pixelsPerSec,
                        isDarkTheme = isDarkTheme,
                        canvasHeightOuter = canvasHeightWithVerticalLine,
                    )
                }
            }
            drawAxis(
                axisDrawable = displayedAxis,
                pixelsPerSec = pixelsPerSec,
                canvasWidth = canvasWidth,
                canvasHeight = canvasWithLabelsHeight,
                textPaint = axisLabelTextPaint
            )
        }
        Canvas(Modifier.matchParentSize().graphicsLayer()) {
            val point = dragPoint ?: return@Canvas
            val pixelsPerSecond = size.width / displayedSeconds
            inset(left = 0f, top = strokeWidth, right = 0f, bottom = axisLabelSize.toPx() + strokeWidth) {
                drawDragPointLineAndTimeLabel(
                    point.copy(y = point.y - strokeWidth), size.width, isDarkTheme, size.height,
                    pixelsPerSecond, displayedAxis, model.startTime, verticalDistanceFromFinger,
                    textMeasurer, dragTimeTextSize, timeDisplayOption
                )
            }
        }
    }
}

private fun DrawScope.drawDragPointLineAndTimeLabel(
    dragPoint: Offset,
    canvasWidth: Float,
    isDarkTheme: Boolean,
    canvasHeightWithVerticalLine: Float,
    pixelsPerSec: Float,
    displayedAxis: AxisDrawable,
    timelineStart: Instant,
    dragPointToTextVerticalDistance: Float,
    textMeasurer: TextMeasurer,
    dragTimeTextSize: TextStyle,
    timeDisplayOption: TimeDisplayOption,
) {
    val horizontallyLimitedDragPoint = Offset(
        x = dragPoint.x.coerceIn(0f, canvasWidth),
        y = dragPoint.y
    )
    val dragLineColor = if (isDarkTheme) Color.White else Color.Black
    val textColor = if (isDarkTheme) Color.Black else Color.White
    drawVerticalDragLine(dragLineColor, horizontallyLimitedDragPoint, canvasHeightWithVerticalLine)

    drawDragTimeLabelWithBackground(
        horizontallyLimitedDragPoint,
        pixelsPerSec,
        displayedAxis,
        timelineStart,
        dragPointToTextVerticalDistance,
        textMeasurer,
        canvasWidth,
        canvasHeightWithVerticalLine,
        dragLineColor,
        dragTimeTextSize,
        textColor,
        timeDisplayOption
    )
}

private fun DrawScope.drawDragTimeLabelWithBackground(
    horizontallyLimitedDragPoint: Offset,
    pixelsPerSec: Float,
    displayedAxis: AxisDrawable,
    timelineStart: Instant,
    dragPointToTextVerticalDistance: Float,
    textMeasurer: TextMeasurer,
    canvasWidth: Float,
    canvasHeightWithVerticalLine: Float,
    dragLineColor: Color,
    dragTimeTextSize: TextStyle,
    textColor: Color,
    timeDisplayOption: TimeDisplayOption,
) {
    val secondsAtDragPoint = horizontallyLimitedDragPoint.x / pixelsPerSec
    val timeAtDragPoint = displayedAxis.startTime.plusSeconds(secondsAtDragPoint.toLong())
    val textHeight = max(0f, horizontallyLimitedDragPoint.y - dragPointToTextVerticalDistance)
    val timeLabel = when (timeDisplayOption) {
        TimeDisplayOption.RELATIVE_TO_NOW -> {
            val now = Instant.now()
            val isInPast = timeAtDragPoint < now
            if (isInPast) {
                getDurationText(fromInstant = timeAtDragPoint, toInstant = now) + " ago"
            } else {
                "in " + getDurationText(fromInstant = timeAtDragPoint, toInstant = now)
            }
        }

        TimeDisplayOption.RELATIVE_TO_START -> {
            getDurationText(
                fromInstant = timelineStart,
                toInstant = timeAtDragPoint
            ) + " in"
        }

        TimeDisplayOption.TIME_BETWEEN -> timeAtDragPoint.getShortTimeText()
        TimeDisplayOption.REGULAR -> when {
            displayedAxis.useDates -> displayedAxis.formatDateAndTime(timeAtDragPoint)
            displayedAxis.widthInSeconds < 900f ->
                timeAtDragPoint.getStringOfPattern(TimeFormat.timePattern.replace("mm", "mm:ss"))
            else -> timeAtDragPoint.getShortTimeText()
        }
    }
    val measuredText =
        textMeasurer.measure(
            timeLabel,
            style = dragTimeTextSize
        )
    val textSize = measuredText.size
    val rectSize = textSize.toSize().times(1.35f)
    val rectTopLeft = Offset(
        x = (horizontallyLimitedDragPoint.x - rectSize.width / 2).coerceIn(
            0f,
            (canvasWidth - rectSize.width).coerceAtLeast(0f)
        ),
        y = (textHeight - rectSize.height / 2).coerceIn(
            0f,
            (canvasHeightWithVerticalLine - rectSize.height).coerceAtLeast(0f)
        )
    )
    drawRoundRect(
        color = dragLineColor,
        size = rectSize,
        topLeft = rectTopLeft,
        cornerRadius = CornerRadius(10.dp.toPx())
    )
    drawText(
        textMeasurer,
        text = timeLabel,
        topLeft = Offset(
            x = rectTopLeft.x + (rectSize.width - textSize.width) / 2,
            y = rectTopLeft.y + (rectSize.height - textSize.height) / 2
        ),
        style = dragTimeTextSize.copy(color = textColor),
    )
}

private fun DrawScope.drawVerticalDragLine(
    dragLineColor: Color,
    horizontallyLimitedDragPoint: Offset,
    canvasHeightWithVerticalLine: Float
) {
    drawLine(
        color = dragLineColor,
        start = Offset(x = horizontallyLimitedDragPoint.x, y = canvasHeightWithVerticalLine),
        end = Offset(x = horizontallyLimitedDragPoint.x, y = 0f),
        strokeWidth = 1.5.dp.toPx(),
        cap = StrokeCap.Round
    )
}

fun DrawScope.drawCurrentTime(
    startTime: Instant,
    timelineWidthInSeconds: Float,
    currentTime: Instant,
    pixelsPerSec: Float,
    isDarkTheme: Boolean,
    canvasHeightOuter: Float,
) {
    val endTime = startTime.plusSeconds(timelineWidthInSeconds.toLong())
    if (startTime.isBefore(currentTime) && endTime.isAfter(currentTime)) {
        val timeStartInSec = Duration.between(startTime, currentTime).seconds
        val timeStartX = timeStartInSec * pixelsPerSec
        val color = if (isDarkTheme) Color.White else Color.Black
        drawLine(
            color = color.copy(alpha = .6f),
            start = Offset(x = timeStartX, y = canvasHeightOuter),
            end = Offset(x = timeStartX, y = 0f),
            strokeWidth = 1.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx())),
            cap = StrokeCap.Round
        )
    }
}

fun DrawScope.drawTimeRange(
    timeRangeDrawable: TimeRangeDrawable,
    canvasHeight: Float,
    pixelsPerSec: Float,
    color: Color,
) {
    val startX = timeRangeDrawable.ingestionStartInSeconds * pixelsPerSec
    val endX = timeRangeDrawable.ingestionEndInSeconds * pixelsPerSec
    val minLineHeight = 12.dp.toPx()
    val horizontalLineWidth = 8.dp.toPx()
    val offset = timeRangeDrawable.intersectionCountWithPreviousRanges * horizontalLineWidth
    val horizontalLineHeight = minLineHeight / 2 + offset
    val verticalLineHeight = minLineHeight + offset
    val verticalLineTopY = canvasHeight - verticalLineHeight
    val horizontalLineY = canvasHeight - horizontalLineHeight
    val verticalLineStrokeWidth = 4.dp.toPx()
    drawLine(
        color = color,
        start = Offset(x = startX, y = verticalLineTopY),
        end = Offset(x = startX, y = canvasHeight),
        strokeWidth = verticalLineStrokeWidth,
        cap = StrokeCap.Round
    )
    drawLine(
        color = color,
        start = Offset(x = startX, y = horizontalLineY),
        end = Offset(x = endX, y = horizontalLineY),
        strokeWidth = horizontalLineWidth,
        cap = StrokeCap.Butt
    )
    drawLine(
        color = color,
        start = Offset(x = endX, y = verticalLineTopY),
        end = Offset(x = endX, y = canvasHeight),
        strokeWidth = verticalLineStrokeWidth,
        cap = StrokeCap.Round
    )
}

fun DrawScope.drawRating(
    startTime: Instant,
    ratingTime: Instant,
    pixelsPerSec: Float,
    canvasHeightOuter: Float,
    rating: ShulginRatingOption,
    textPaint: Paint
) {
    val timeStartInSec = Duration.between(startTime, ratingTime).seconds
    val timeStartX = timeStartInSec * pixelsPerSec
    val lineHeight = textPaint.textSize
    val lines = rating.verticalSign.split("\n")
    val signHeight = lines.size * lineHeight
    val verticalLineHeight = (canvasHeightOuter - 2 * lineHeight - signHeight) / 2
    drawLine(
        color = Color.Gray,
        start = Offset(x = timeStartX, y = 0f),
        end = Offset(x = timeStartX, y = verticalLineHeight),
        strokeWidth = 3.dp.toPx(),
        cap = StrokeCap.Round
    )
    var y = verticalLineHeight + 1.5f * lineHeight
    drawContext.canvas.nativeCanvas.apply {
        for (line in lines) {
            drawText(
                line,
                timeStartX,
                y,
                textPaint
            )
            y += lineHeight
        }
    }
    drawLine(
        color = Color.Gray,
        start = Offset(x = timeStartX, y = y),
        end = Offset(x = timeStartX, y = canvasHeightOuter),
        strokeWidth = 4.dp.toPx(),
        cap = StrokeCap.Round
    )
}

fun DrawScope.drawTimedNote(
    startTime: Instant,
    noteTime: Instant,
    pixelsPerSec: Float,
    canvasHeightOuter: Float,
    color: AdaptiveColor,
    isDarkTheme: Boolean
) {
    val timeStartInSec = Duration.between(startTime, noteTime).seconds
    val timeStartX = timeStartInSec * pixelsPerSec
    val strokeWidth = 3.dp.toPx()
    drawLine(
        color = color.getComposeColor(isDarkTheme = isDarkTheme),
        start = Offset(x = timeStartX, y = 0f),
        end = Offset(x = timeStartX, y = canvasHeightOuter),
        strokeWidth = strokeWidth,
        cap = StrokeCap.Round,
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(strokeWidth, strokeWidth * 2))
    )
}

fun DrawScope.drawAxis(
    axisDrawable: AxisDrawable,
    pixelsPerSec: Float,
    canvasWidth: Float,
    canvasHeight: Float,
    textPaint: Paint
) {
    val labelSpacing = 10.dp.toPx()
    val widestLabel = when {
        axisDrawable.useDates && axisDrawable.widthInSeconds <= 7 * 86_400f -> "12/31 00:00"
        axisDrawable.useDates -> "12/31"
        axisDrawable.widthInSeconds < 5 * 60 -> "00:00:00"
        axisDrawable.widthInSeconds < 3 * 3600 -> "00:00"
        else -> "00"
    }
    val minimumTickSpacing = maxOf(44.dp.toPx(), textPaint.measureText(widestLabel) + labelSpacing)
    val fullHours = fitAxisLabels(
        ticks = axisDrawable.getFullHours(
            pixelsPerSec = pixelsPerSec,
            widthInPixels = canvasWidth,
            minLabelSpacingPixels = minimumTickSpacing
        ),
        width = canvasWidth,
        spacing = labelSpacing,
        measureText = { textPaint.measureText(it) }
    )
    drawContext.canvas.nativeCanvas.apply {
        fullHours.forEach { fullHour ->
            drawText(
                fullHour.label,
                fullHour.distanceFromStart,
                canvasHeight,
                textPaint
            )
        }
    }
}
