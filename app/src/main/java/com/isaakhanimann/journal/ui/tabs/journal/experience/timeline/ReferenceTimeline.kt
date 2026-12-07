package com.isaakhanimann.journal.ui.tabs.journal.experience.timeline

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
        val fillPath = Path().apply {
            addPath(path)
            lineTo((offset + curve.points.last().seconds) * pixelsPerSec, height)
            lineTo(offset * pixelsPerSec, height)
            close()
        }
        scope.drawPath(fillPath, lineColor.copy(alpha = shapeAlpha))
        scope.drawPath(path, lineColor, style = scope.normalStroke)
    }
}
