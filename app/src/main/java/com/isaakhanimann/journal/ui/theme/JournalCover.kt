package com.isaakhanimann.journal.ui.theme

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

@Composable
internal fun JournalCover(
    accent: Color,
    modifier: Modifier = Modifier,
    animateArtwork: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    val context = LocalContext.current
    val rich = LocalJournalMotion.current
    val supportsBlur = remember(context) {
        Build.VERSION.SDK_INT >= 31 && !(context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).isLowRamDevice
    }
    val animated = animateArtwork && rich
    val reveal = remember { Animatable(if (animated) 0f else 1f) }
    LaunchedEffect(animated) {
        if (animated) reveal.animateTo(1f, tween(430, easing = LinearOutSlowInEasing)) else reveal.snapTo(1f)
    }
    val base = remember(accent) {
        Brush.linearGradient(listOf(lerp(accent, Color.Black, .48f), accent, Color(0xFF201932)))
    }
    val artwork = remember(accent, supportsBlur) {
        Modifier.drawWithCache {
            val w = size.width
            val h = size.height
            val glow = lerp(accent, Color(0xFFFFBDDD), .6f)
            val backlight = Brush.radialGradient(listOf(glow.copy(alpha = .7f), Color.Transparent),
                center = Offset(w * .80f, h * .26f), radius = (w * .47f).coerceAtLeast(1f))
            val ribbon = Path().apply {
                moveTo(w * .44f, h * 1.2f)
                cubicTo(w * .76f, h * .86f, w * .58f, h * .03f, w * .96f, -h * .2f)
                lineTo(w * 1.14f, -h * .2f)
                cubicTo(w * .78f, h * .32f, w * .90f, h * .94f, w * .5f, h * 1.2f)
                close()
            }
            onDrawBehind {
                drawRect(backlight)
                drawPath(ribbon, glow.copy(alpha = if (supportsBlur) .50f else .19f))
                val center = Offset(w * .89f, h * .67f)
                for (ring in 1..5) {
                    drawCircle(glow.copy(alpha = .28f), radius = h * (.20f + ring * .12f),
                        center = center, style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx()))
                }
            }
        }
    }
    val shade = remember {
        Brush.horizontalGradient(listOf(Color.Black.copy(alpha = .42f), Color.Black.copy(alpha = .23f), Color.Transparent))
    }
    Box(modifier.fillMaxWidth().clip(MaterialTheme.shapes.extraLarge).background(base)) {
        Spacer(Modifier.matchParentSize()
            .graphicsLayer {
                val remaining = 1f - reveal.value
                translationX = size.width * .055f * remaining
                alpha = 1f - .42f * remaining
            }
            .then(if (supportsBlur) Modifier.blur(3.dp) else Modifier)
            .then(artwork))
        Spacer(Modifier.matchParentSize().background(shade))
        CompositionLocalProvider(LocalContentColor provides Color(0xFFFFF8F4)) {
            Column(Modifier.fillMaxWidth().padding(22.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
        }
    }
}
