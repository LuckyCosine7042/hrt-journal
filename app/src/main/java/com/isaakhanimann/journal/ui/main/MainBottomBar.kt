@file:OptIn(ExperimentalMaterial3Api::class)

package com.isaakhanimann.journal.ui.main

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.graphics.graphicsLayer
import kotlin.math.abs
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.isaakhanimann.journal.localization.i18n
import com.isaakhanimann.journal.ui.main.navigation.routes.TopLevelDestination
import com.isaakhanimann.journal.ui.main.navigation.routes.TopLevelDestinations
import com.isaakhanimann.journal.ui.theme.journalSettleEasing
import kotlinx.coroutines.flow.collectLatest

/**
 * Hide-on-scroll behavior for the bottom bar, using the official Material3 implementation.
 */
@Composable
fun rememberBottomBarScrollBehavior(canScroll: () -> Boolean): BottomAppBarScrollBehavior =
    BottomAppBarDefaults.exitAlwaysScrollBehavior(canScroll = canScroll)

/**
 * The nested-scroll connection that drives [behavior].
 *
 * On top of the official connection an `onPreScroll` hook is added so an upward swipe at the top of
 * a list (`available.y > 0` while the bar is still collapsed) reveals the bar again instead of being
 * swallowed by the list.
 */
fun bottomBarNestedScrollConnection(
    behavior: BottomAppBarScrollBehavior
): NestedScrollConnection {
    val official = behavior.nestedScrollConnection
    return object : NestedScrollConnection {
        override fun onPreScroll(
            available: Offset,
            source: NestedScrollSource
        ): Offset {
            val state = behavior.state
            if (available.y > 0f && state.heightOffset < 0f) {
                val next = (state.heightOffset + available.y)
                    .coerceIn(state.heightOffsetLimit, 0f)
                val consumedY = next - state.heightOffset
                state.heightOffset = next
                return Offset(0f, consumedY)
            }
            return Offset.Zero
        }

        override fun onPostScroll(
            consumed: Offset,
            available: Offset,
            source: NestedScrollSource
        ): Offset = official.onPostScroll(consumed, available, source)
    }
}

/**
 * Bottom navigation bar of the top-level tabs.
 *
 * The bar is an overlay: the page background stays full-screen and tab content adds
 * [bottomBarOverlayPadding] so lists are not covered.
 */
@Composable
internal fun BottomNavigationBar(
    backdrop: DockBackdrop?,
    visible: Boolean,
    selectedDestination: TopLevelDestination?,
    scrollBehavior: BottomAppBarScrollBehavior,
    isPinned: Boolean,
    motionEnabled: Boolean,
    previewIndex: () -> Float?,
    onTabSelected: (TopLevelDestination) -> Unit,
    onMeasuredHeightChanged: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val destinations = TopLevelDestinations.all
    val selectedIndex = destinations.indexOf(selectedDestination).coerceAtLeast(0)
    val indicator = remember { Animatable(selectedIndex.toFloat()) }
    LaunchedEffect(selectedIndex, motionEnabled) {
        snapshotFlow(previewIndex).collectLatest { preview ->
            if (motionEnabled && preview == null) {
                indicator.animateTo(selectedIndex.toFloat(), spring(dampingRatio = .86f, stiffness = 320f))
            } else {
                indicator.snapTo(if (motionEnabled) preview ?: selectedIndex.toFloat() else selectedIndex.toFloat())
            }
        }
    }
    val follower = animateFloatAsState(
        targetValue = selectedIndex.toFloat(),
        animationSpec = if (motionEnabled) spring(dampingRatio = 0.94f, stiffness = 185f) else snap(),
        label = "Dock afterglow"
    )
    val selection = { indicator.value.coerceIn(0f, destinations.lastIndex.toFloat()) }
    val stretch = { abs(selection() - follower.value).coerceAtMost(.8f) }
    val dark = isSystemInDarkTheme()
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = if (motionEnabled) slideInVertically(spring(dampingRatio = .94f, stiffness = 330f)) { it / 2 } + fadeIn(tween(210, easing = journalSettleEasing)) else EnterTransition.None,
        exit = if (motionEnabled) slideOutVertically(tween(225, easing = journalSettleEasing)) { it / 2 } + fadeOut(tween(190)) else ExitTransition.None
    ) {
        val scheme = MaterialTheme.colorScheme
        Box(
            Modifier.fillMaxWidth()
                .onSizeChanged { size ->
                    onMeasuredHeightChanged(size.height)
                    scrollBehavior.state.heightOffsetLimit = -size.height.toFloat()
                }
                .offset { IntOffset(0, if (isPinned) 0 else -scrollBehavior.state.heightOffset.toInt()) }
                .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
                .padding(start = 10.dp, end = 10.dp, bottom = 7.dp)
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(50),
                color = Color.Transparent,
                shadowElevation = 5.dp
            ) {
                Box {
                    if (backdrop != null) {
                        DockGlassSample(backdrop, destinations.size,
                            rtl = LocalLayoutDirection.current == LayoutDirection.Rtl,
                            selection = selection, stretch = stretch, modifier = Modifier.matchParentSize())
                    }
                    Spacer(Modifier.matchParentSize().glassShell(scheme.surface, dark, backdrop != null))
                    BoxWithConstraints(Modifier.padding(horizontal = 3.dp, vertical = 5.dp)) {
                        val slotWidth = maxWidth / destinations.size
                        val direction = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1 else 1
                        Box(Modifier.align(Alignment.CenterStart).width(slotWidth).height(51.dp)
                            .graphicsLayer {
                                val deformation = stretch()
                                translationX = slotWidth.toPx() * selection() * direction
                                scaleX = dockLensWidthScale(deformation)
                                scaleY = dockLensHeightScale(deformation)
                            }
                            .padding(horizontal = 3.dp)
                            .glassLens(scheme.primary, dark)
                        )
                        Row(Modifier.fillMaxWidth().selectableGroup()) {
                            destinations.forEach { destination ->
                                val selected = destination == selectedDestination
                                val interaction = remember { MutableInteractionSource() }
                                val pressed by interaction.collectIsPressedAsState()
                                val scale = animateFloatAsState(
                                    if (motionEnabled && pressed) 0.91f else 1f,
                                    if (motionEnabled) spring(dampingRatio = 0.72f, stiffness = 600f) else snap(),
                                    label = "Dock press"
                                )
                                val tint = if (selected) scheme.primary else scheme.onSurface
                                Column(
                                    modifier = Modifier.weight(1f).guideTab(destination).selectable(
                                        selected = selected,
                                        interactionSource = interaction,
                                        indication = null,
                                        role = Role.Tab,
                                        onClick = { onTabSelected(destination) }
                                    ).heightIn(min = 54.dp).graphicsLayer {
                                        scaleX = scale.value
                                        scaleY = scale.value
                                    },
                                    verticalArrangement = Arrangement.Center,
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    if (destination == TopLevelDestinations.Hrt) {
                                        Text("🍥", style = MaterialTheme.typography.titleMedium,
                                            modifier = Modifier.clearAndSetSemantics { })
                                    } else Icon(
                                        if (selected) destination.iconSelected else destination.icon,
                                        contentDescription = null, tint = tint, modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(Modifier.height(3.dp))
                                    Text(
                                        text = i18n(if (destination == TopLevelDestinations.Substances) "ui_bottom_library" else destination.labelKey),
                                        color = tint, style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1, overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Draw the tinted body and specular rim together without blurring the navigation text. */
private fun Modifier.glassShell(tint: Color, dark: Boolean, live: Boolean): Modifier = drawWithCache {
    val radius = CornerRadius(size.height / 2)
    val body = if (live) (if (dark) .54f else .65f) else .96f
    val shell = Brush.verticalGradient(listOf(
        lerp(tint, Color.White, if (dark) .19f else .8f).copy(alpha = body),
        tint.copy(alpha = body),
        lerp(tint, if (dark) Color.White else Color.Black, .07f).copy(alpha = body)
    ))
    val rim = Brush.linearGradient(listOf(
        Color.White.copy(alpha = .86f), Color.White.copy(alpha = .08f),
        Color.Black.copy(alpha = if (dark) .2f else .15f), Color.White.copy(alpha = .72f)
    ), start = Offset.Zero, end = Offset(size.width, size.height))
    onDrawBehind {
        drawRoundRect(shell, cornerRadius = radius)
        drawRoundRect(rim, cornerRadius = radius, style = Stroke(1.5.dp.toPx()))
    }
}

private fun Modifier.glassLens(accent: Color, dark: Boolean): Modifier = drawWithCache {
    val radius = CornerRadius(size.minDimension / 2)
    val body = Brush.verticalGradient(listOf(
        Color.White.copy(alpha = if (dark) .23f else .56f),
        accent.copy(alpha = if (dark) .12f else .09f),
        accent.copy(alpha = if (dark) .20f else .14f)
    ))
    val glint = Brush.linearGradient(listOf(
        Color.White.copy(alpha = .78f), Color.Transparent, Color.White.copy(alpha = .30f)
    ), start = Offset.Zero, end = Offset(size.width * .8f, size.height))
    onDrawBehind {
        drawRoundRect(body, cornerRadius = radius)
        drawRoundRect(glint, cornerRadius = radius, style = Stroke(.7.dp.toPx()))
    }
}
