package com.isaakhanimann.journal.ui.main

import android.app.ActivityManager
import android.database.ContentObserver
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp

internal class DockBackdrop(val scene: GraphicsLayer) {
    var origin by mutableStateOf(Offset.Zero)
}

internal fun dockLensWidthScale(stretch: Float) = 1f + stretch * .17f
internal fun dockLensHeightScale(stretch: Float) = 1f - stretch * .07f

@Composable
internal fun rememberDockBackdrop(): DockBackdrop? {
    val context = LocalContext.current
    val resolver = context.contentResolver
    val view = LocalView.current
    val capable = remember(context, view) {
        Build.VERSION.SDK_INT >= 31 && view.isHardwareAccelerated &&
            context.getSystemService(ActivityManager::class.java)?.isLowRamDevice == false
    }
    if (!capable) return null
    val key = "high_text_contrast_enabled"
    val initialContrast = remember(resolver) { Settings.Secure.getInt(resolver, key, 0) == 1 }
    val highContrast by produceState(initialContrast, resolver) {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                value = Settings.Secure.getInt(resolver, key, 0) == 1
            }
        }
        resolver.registerContentObserver(Settings.Secure.getUriFor(key), false, observer)
        awaitDispose { resolver.unregisterContentObserver(observer) }
    }
    if (highContrast) return null
    val scene = rememberGraphicsLayer()
    return remember(scene) { DockBackdrop(scene) }
}

internal fun Modifier.recordDockBackdrop(backdrop: DockBackdrop?): Modifier {
    if (backdrop == null) return this
    return onGloballyPositioned { backdrop.origin = it.positionInRoot() }.drawWithContent {
        backdrop.scene.record { this@drawWithContent.drawContent() }
        drawLayer(backdrop.scene)
    }
}

/** Both draws reuse the page's display list. The blur is limited to the dock-sized slice. */
@Composable
internal fun DockGlassSample(
    backdrop: DockBackdrop,
    slotCount: Int,
    rtl: Boolean,
    selection: () -> Float,
    stretch: () -> Float,
    modifier: Modifier
) {
    var origin by remember { mutableStateOf(Offset.Zero) }
    Spacer(modifier.onGloballyPositioned { origin = it.positionInRoot() }.drawWithCache {
        val delta = backdrop.origin - origin
        val radius = 6.dp.toPx()
        val slice = obtainGraphicsLayer().apply { renderEffect = BlurEffect(radius, radius, TileMode.Clamp) }
        slice.record {
            translate(delta.x, delta.y) { drawLayer(backdrop.scene) }
        }
        val inset = 3.dp.toPx()
        val slot = (size.width - 2 * inset) / slotCount
        val restingHalfHeight = 25.5.dp.toPx().coerceAtMost(size.height / 2)
        val lens = Path()
        val shell = Rect(Offset.Zero, size)
        val lip = minOf(3.dp.toPx(), size.minDimension / 4)
        val edge = Path().apply {
            fillType = PathFillType.EvenOdd
            addRoundRect(RoundRect(shell, CornerRadius(size.height / 2)))
            addRoundRect(RoundRect(shell.deflate(lip), CornerRadius(size.height / 2 - lip)))
        }
        onDrawBehind {
            drawLayer(slice)
            clipPath(edge) {
                scale(1.045f, pivot = center) { drawLayer(slice) }
            }
            val index = selection().coerceIn(0f, (slotCount - 1).toFloat())
            val x = inset + slot * ((if (rtl) slotCount - 1 - index else index) + .5f)
            val deformation = stretch()
            val halfWidth = (slot / 2 - inset).coerceAtLeast(0f) * dockLensWidthScale(deformation)
            val halfHeight = restingHalfHeight * dockLensHeightScale(deformation)
            val bounds = Rect(x - halfWidth, center.y - halfHeight, x + halfWidth, center.y + halfHeight)
            lens.reset()
            lens.addRoundRect(RoundRect(bounds, CornerRadius(minOf(halfWidth, halfHeight))))
            clipPath(lens) {
                scale(1.16f, pivot = Offset(x, center.y)) { drawLayer(slice) }
            }
        }
    })
}
