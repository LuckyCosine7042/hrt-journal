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

package com.isaakhanimann.journal.ui.main.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.ui.unit.IntOffset
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.scene.Scene

internal const val DATE_MOTION_ROLE = "journal.dateMotion"
internal enum class DateMotionRole { List, Reader }

private fun AnimatedContentTransitionScope<Scene<NavKey>>.directionalTransition(
    direction: Int,
): ContentTransform {
    val from = initialState.metadata[DATE_MOTION_ROLE]
    val to = targetState.metadata[DATE_MOTION_ROLE]
    if ((from == DateMotionRole.List && to == DateMotionRole.Reader) ||
        (from == DateMotionRole.Reader && to == DateMotionRole.List)
    ) {
        // Keep the list stationary underneath the expanding or returning date tile.
        return fadeIn(tween(100)) togetherWith ExitTransition.KeepUntilTransitionsFinished
    }
    val horizontalDirection = if (direction < 0) -1 else 1
    val enterMotion = spring(dampingRatio = .96f, stiffness = 300f, visibilityThreshold = IntOffset(1, 1))
    val exitMotion = spring(dampingRatio = 1f, stiffness = 455f, visibilityThreshold = IntOffset(1, 1))
    val settle = spring<Float>(dampingRatio = .96f, stiffness = 410f)
    return (slideInHorizontally(
        enterMotion,
        initialOffsetX = { width -> width * 19 / 100 * horizontalDirection }
    ) + scaleIn(initialScale = .965f, animationSpec = settle) + fadeIn(tween(DIRECTIONAL_NAVIGATION_FADE_MS, easing = LinearOutSlowInEasing))) togetherWith
        (slideOutHorizontally(
            exitMotion,
            targetOffsetX = { width -> -width * 5 / 100 * horizontalDirection }
        ) + scaleOut(targetScale = .975f, animationSpec = settle) + fadeOut(tween(DIRECTIONAL_NAVIGATION_FADE_MS, easing = FastOutSlowInEasing)))
}

fun navTransitionSpecForDirection(
    direction: Int,
    agoraStyle: Boolean = true
): AnimatedContentTransitionScope<Scene<NavKey>>.() -> ContentTransform = {
    if (agoraStyle) {
        directionalTransition(direction)
    } else {
        EnterTransition.None togetherWith ExitTransition.None
    }
}

/** Directional navigation for pushing a destination onto the current tab stack. */
val minimalNavTransitionSpec = navTransitionSpecForDirection(1)

fun popNavTransitionSpecForDirection(
    direction: Int,
    agoraStyle: Boolean = true,
): AnimatedContentTransitionScope<Scene<NavKey>>.() -> ContentTransform = {
    if (agoraStyle) directionalTransition(direction)
    else EnterTransition.None togetherWith ExitTransition.None
}

fun predictivePopTransitionSpecForDirection(
    direction: Int,
    agoraStyle: Boolean = true,
): AnimatedContentTransitionScope<Scene<NavKey>>.(Int) -> ContentTransform = {
    if (agoraStyle) directionalTransition(direction)
    else EnterTransition.None togetherWith ExitTransition.None
}
