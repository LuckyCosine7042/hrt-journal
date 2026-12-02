@file:OptIn(ExperimentalMaterial3Api::class)

package com.isaakhanimann.journal.ui.main

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.draw.blur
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
fun BottomNavigationBar(
    visible: Boolean,
    selectedDestination: TopLevelDestination?,
    scrollBehavior: BottomAppBarScrollBehavior,
    isPinned: Boolean,
    motionEnabled: Boolean,
    onTabSelected: (TopLevelDestination) -> Unit,
    onMeasuredHeightChanged: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val destinations = TopLevelDestinations.all
    val selectedIndex = destinations.indexOf(selectedDestination).coerceAtLeast(0)
    val indicator = animateFloatAsState(
        targetValue = selectedIndex.toFloat(),
        animationSpec = if (motionEnabled) spring(dampingRatio = 0.84f, stiffness = 480f) else snap(),
        label = "Dock selection"
    )
    val follower = animateFloatAsState(
        targetValue = selectedIndex.toFloat(),
        animationSpec = if (motionEnabled) spring(dampingRatio = 0.93f, stiffness = 220f) else snap(),
        label = "Dock afterglow"
    )
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = if (motionEnabled) slideInVertically(tween(220, easing = FastOutSlowInEasing)) { it / 2 } + fadeIn(tween(150)) else EnterTransition.None,
        exit = if (motionEnabled) slideOutVertically(tween(160)) { it / 2 } + fadeOut(tween(120)) else ExitTransition.None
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
                shape = RoundedCornerShape(28.dp),
                color = scheme.surfaceContainerLow.copy(alpha = 0.96f),
                border = BorderStroke(1.dp, scheme.outlineVariant),
                shadowElevation = 5.dp
            ) {
                BoxWithConstraints(Modifier.padding(horizontal = 2.dp, vertical = 4.dp)) {
                    val slotWidth = maxWidth / destinations.size
                    val direction = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1 else 1
                    val pill = RoundedCornerShape(23.dp)
                    val fill = remember(scheme) {
                        Brush.verticalGradient(listOf(
                            lerp(scheme.primaryContainer, Color.White, .14f),
                            scheme.primaryContainer,
                            lerp(scheme.primaryContainer, scheme.primary, .10f)
                        ))
                    }
                    if (motionEnabled) {
                        Spacer(Modifier.align(Alignment.CenterStart).width(slotWidth).height(38.dp)
                            .graphicsLayer {
                                val lag = (indicator.value - follower.value).coerceIn(-.65f, .65f)
                                translationX = (indicator.value - lag) * slotWidth.toPx() * direction
                                scaleX = 1f + abs(lag) * .65f
                                alpha = (abs(lag) * .52f).coerceAtMost(.30f)
                            }
                            .padding(horizontal = 4.dp).blur(7.dp).background(scheme.primary, pill))
                    }
                    Box(
                        Modifier.align(Alignment.CenterStart)
                            .width(slotWidth)
                            .height(49.dp)
                            .graphicsLayer {
                                translationX = slotWidth.toPx() * indicator.value * direction
                                val stretch = abs(indicator.value - follower.value).coerceAtMost(0.65f)
                                scaleX = 1f + .12f * stretch
                                scaleY = 1f - .06f * stretch
                            }
                            .padding(horizontal = 2.dp)
                            .background(fill, pill)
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
                            val tint = if (selected) scheme.onPrimaryContainer else scheme.onSurfaceVariant
                            Column(
                                modifier = Modifier.weight(1f).selectable(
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
