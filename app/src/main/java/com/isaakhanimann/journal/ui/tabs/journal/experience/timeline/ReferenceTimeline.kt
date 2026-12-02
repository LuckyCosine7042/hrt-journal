package com.isaakhanimann.journal.ui.tabs.journal.experience.timeline

import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.isaakhanimann.journal.data.room.experiences.entities.AdaptiveColor
import com.isaakhanimann.journal.data.substances.classes.roa.RoaKineticCurve
import java.time.Duration
import java.time.Instant

data class ReferenceTimeline(
    val startTime: Instant,
    val color: AdaptiveColor,
    val curve: RoaKineticCurve,
) {
    private fun startSecondsFrom(start: Instant): Float =
        Duration.between(start, startTime).seconds.toFloat()

    fun endSecondsFrom(start: Instant): Float = startSecondsFrom(start) + curve.points.last().seconds

    fun draw(scope: DrawScope, start: Instant, pixelsPerSec: Float, height: Float, isDark: Boolean) {
        val offset = startSecondsFrom(start)
        val path = Path()
        curve.points.forEachIndexed { index, point ->
            val x = (offset + point.seconds) * pixelsPerSec
            val y = height * (1f - 0.88f * point.fractionOfPeak)
            if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        val lineColor = color.getComposeColor(isDark)
        scope.drawPath(path, lineColor, style = androidx.compose.ui.graphics.drawscope.Stroke(with(scope) { 2.4.dp.toPx() }))
        path.lineTo((offset + curve.points.last().seconds) * pixelsPerSec, height)
        path.lineTo(offset * pixelsPerSec, height)
        path.close()
        scope.drawPath(path, androidx.compose.ui.graphics.Brush.verticalGradient(
            listOf(lineColor.copy(alpha = .28f), lineColor.copy(alpha = .03f)), startY = 0f, endY = height.coerceAtLeast(1f)))
    }
}
