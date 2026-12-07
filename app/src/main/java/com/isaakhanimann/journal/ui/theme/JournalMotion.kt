package com.isaakhanimann.journal.ui.theme

import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.SharedTransitionScope.ResizeMode.Companion.scaleToBounds
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.ui.layout.ContentScale
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.navigation3.ui.LocalNavAnimatedContentScope
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.launch

internal val LocalJournalMotion = staticCompositionLocalOf { true }
internal val LocalJournalSharedScope = staticCompositionLocalOf<SharedTransitionScope?> { null }

@Composable
internal fun Modifier.journalTitle(key: String?): Modifier {
    val scope = LocalJournalSharedScope.current ?: return this
    if (key == null) return this
    val scene = LocalNavAnimatedContentScope.current
    return with(scope) {
        this@journalTitle.sharedBounds(
            sharedContentState = rememberSharedContentState(key),
            animatedVisibilityScope = scene,
            boundsTransform = { _, _ -> spring(dampingRatio = 0.95f, stiffness = 570f) }
        )
    }
}

internal val journalSettleEasing = CubicBezierEasing(.28f, .06f, .18f, 1f)
private val dateCloseEasing = CubicBezierEasing(.34f, .04f, .22f, 1f)
private const val DATE_OPEN_MILLIS = 580
private const val DATE_CLOSE_MILLIS = 460

private fun dateOpacityEasing(movement: Easing, beginsAt: Float, finishesAt: Float) = Easing { fraction ->
    val progress = ((movement.transform(fraction) - beginsAt) / (finishesAt - beginsAt)).coerceIn(0f, 1f)
    progress * progress * (3f - 2f * progress)
}

private val readerAppears = dateOpacityEasing(journalSettleEasing, .36f, .94f)
private val tileDisappears = dateOpacityEasing(journalSettleEasing, .14f, .69f)
private val tileAppears = dateOpacityEasing(dateCloseEasing, .33f, .93f)
private val readerDisappears = dateOpacityEasing(dateCloseEasing, .16f, .74f)

private class DateRevealShape(private val fullWidth: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val tileWidth = with(density) { 60.dp.toPx() }
        val remaining = ((fullWidth - size.width) / (fullWidth - tileWidth).coerceAtLeast(1f))
            .coerceIn(0f, 1f)
        val radius = with(density) { 16.dp.toPx() } * remaining
        return Outline.Rounded(RoundRect(0f, 0f, size.width, size.height, CornerRadius(radius)))
    }
}

@Composable
internal fun Modifier.journalDateBounds(id: Int?, isReader: Boolean = false): Modifier {
    val scope = LocalJournalSharedScope.current ?: return this
    if (id == null) return this
    val scene = LocalNavAnimatedContentScope.current
    val windowWidth = LocalWindowInfo.current.containerSize.width
    val revealShape = remember(windowWidth) { DateRevealShape(windowWidth.toFloat()) }
    return with(scope) {
        this@journalDateBounds.sharedBounds(
            sharedContentState = rememberSharedContentState("experience-date:$id"),
            animatedVisibilityScope = scene,
            enter = fadeIn(if (isReader) tween(DATE_OPEN_MILLIS, easing = readerAppears)
                else tween(DATE_CLOSE_MILLIS, easing = tileAppears)),
            exit = fadeOut(if (isReader) tween(DATE_CLOSE_MILLIS, easing = readerDisappears)
                else tween(DATE_OPEN_MILLIS, easing = tileDisappears)),
            resizeMode = scaleToBounds(ContentScale.Crop, androidx.compose.ui.Alignment.Center),
            clipInOverlayDuringTransition = OverlayClip(revealShape),
            boundsTransform = { start, end ->
                if (end.width > start.width) tween(DATE_OPEN_MILLIS, easing = journalSettleEasing)
                else tween(DATE_CLOSE_MILLIS, easing = dateCloseEasing)
            }
        )
    }
}

/** Keep the hit target still while the surface settles and reflects the release point. */
@Composable
internal fun Modifier.journalAction(onClick: () -> Unit): Modifier {
    if (!LocalJournalMotion.current) return clickable(onClick = onClick)
    val source = remember { MutableInteractionSource() }
    val depth = remember { Animatable(0f) }
    val echo = remember { Animatable(1f) }
    var origin by remember { mutableStateOf(Offset.Zero) }
    val color = MaterialTheme.colorScheme.primary
    LaunchedEffect(source) {
        source.interactions.filterIsInstance<PressInteraction>().collectLatest { event ->
            when (event) {
                is PressInteraction.Press -> {
                    origin = event.pressPosition
                    echo.snapTo(1f)
                    depth.animateTo(1f, tween(75))
                }
                is PressInteraction.Release -> coroutineScope {
                    launch { depth.animateTo(0f, spring(dampingRatio = .72f, stiffness = 560f)) }
                    launch {
                        echo.snapTo(0f)
                        echo.animateTo(1f, tween(330, easing = LinearOutSlowInEasing))
                    }
                }
                is PressInteraction.Cancel -> {
                    echo.snapTo(1f)
                    depth.animateTo(0f, spring(stiffness = 720f))
                }
            }
        }
    }
    return this.clickable(interactionSource = source, indication = LocalIndication.current, onClick = onClick)
        .graphicsLayer {
            scaleX = 1f - .018f * depth.value
            scaleY = 1f - .028f * depth.value
        }
        .drawWithContent {
            drawContent()
            val progress = echo.value
            if (progress < 1f && origin.x.isFinite() && origin.y.isFinite()) {
                clipRect {
                    drawCircle(color.copy(alpha = .20f * (1f - progress)), radius = (8 + 46 * progress).dp.toPx(),
                        center = origin, style = Stroke(1.5.dp.toPx()))
                }
            }
        }
}
