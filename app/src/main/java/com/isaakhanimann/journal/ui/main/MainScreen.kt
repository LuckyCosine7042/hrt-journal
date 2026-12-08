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

package com.isaakhanimann.journal.ui.main

import androidx.compose.animation.SharedTransitionLayout
import com.isaakhanimann.journal.ui.theme.LocalJournalMotion
import com.isaakhanimann.journal.ui.theme.LocalJournalSharedScope
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.isaakhanimann.journal.ui.main.navigation.routes.TopLevelDestination
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.core.util.Consumer
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation3.ui.NavDisplay
import com.isaakhanimann.journal.localization.I18n
import com.isaakhanimann.journal.localization.i18n
import com.isaakhanimann.journal.ui.main.navigation.Nav3TabManager
import com.isaakhanimann.journal.ui.main.navigation.decoratedEntries
import com.isaakhanimann.journal.ui.main.navigation.navTransitionSpecForDirection
import com.isaakhanimann.journal.ui.main.navigation.nav3EntryProvider
import com.isaakhanimann.journal.ui.main.navigation.popNavTransitionSpecForDirection
import com.isaakhanimann.journal.ui.main.navigation.predictivePopTransitionSpecForDirection
import com.isaakhanimann.journal.ui.main.navigation.rememberNav3TabManager
import com.isaakhanimann.journal.ui.main.navigation.routes.AddIngestionRoute
import com.isaakhanimann.journal.ui.main.navigation.routes.CategoryRoute
import com.isaakhanimann.journal.ui.main.navigation.routes.ChooseRouteOfAddIngestionRoute
import com.isaakhanimann.journal.ui.main.navigation.routes.ExperienceRoute
import com.isaakhanimann.journal.ui.main.navigation.routes.QuickTimedNoteRoute
import com.isaakhanimann.journal.ui.main.navigation.routes.SubstanceCompanionRoute
import com.isaakhanimann.journal.ui.main.navigation.routes.SubstanceRoute
import com.isaakhanimann.journal.ui.main.navigation.routes.TimeCapsuleRoute
import com.isaakhanimann.journal.ui.main.navigation.routes.TopLevelDestinations
import com.isaakhanimann.journal.ui.notifications.EXTRA_EXPERIENCE_ID
import com.isaakhanimann.journal.ui.notifications.EXTRA_NAVIGATE_TO
import com.isaakhanimann.journal.ui.notifications.EXTRA_SUBSTANCE_NAME
import com.isaakhanimann.journal.ui.notifications.NAV_ADD_INGESTION
import com.isaakhanimann.journal.ui.notifications.NAV_CHOOSE_ROUTE
import com.isaakhanimann.journal.ui.notifications.NAV_QUICK_NOTE
import com.isaakhanimann.journal.ui.notifications.NAV_STATS
import com.isaakhanimann.journal.ui.notifications.NAV_SUBSTANCE
import com.isaakhanimann.journal.ui.notifications.NAV_SUBSTANCE_COMPANION
import com.isaakhanimann.journal.ui.notifications.NAV_TIME_CAPSULE
import com.isaakhanimann.journal.ui.utils.keyboard.isKeyboardOpen

import com.isaakhanimann.journal.ui.main.navigation.routes.EnhancedMedicationRoute
import org.localjournal.mobile.appearance.WallpaperHost
import org.localjournal.mobile.updates.StartupUpdateDialog
import kotlinx.coroutines.launch

private const val TAG = "MainScreen"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(viewModel: MainScreenViewModel = hiltViewModel()) {
    val selectedLanguageKey by viewModel.selectedLanguageFlow.collectAsState()
    LaunchedEffect(selectedLanguageKey) { I18n.setPreferredLanguageKey(selectedLanguageKey) }
    val rootTabTransitionsEnabled = viewModel.isRootTabTransitionsEnabledFlow.collectAsState().value
    val isAccepted = viewModel.isAcceptedFlow.collectAsState().value
    val isAppLockEnabled = viewModel.isAppLockEnabledFlow.collectAsState().value
    val isUnlocked = viewModel.isUnlockedFlow.collectAsState().value
    val context = LocalContext.current
    val guidePrefs = remember(context) { context.getSharedPreferences("first_run_guide", 0) }
    val showGuide = remember { mutableStateOf(guidePrefs.getBoolean("pending", false)) }
    val pendingIntent = rememberPendingNavigationIntent()
    if (isAccepted == null || isAppLockEnabled == null) {
        Box(modifier = Modifier.fillMaxSize())
    } else if (!isAccepted) {
        AcceptConditionsScreen(onTapAccept = {
            guidePrefs.edit().putBoolean("pending", true).apply()
            showGuide.value = true
            viewModel.accept()
        })
    } else if (isAppLockEnabled && !isUnlocked) {
        AppLockScreen(onUnlocked = viewModel::markUnlocked)
    } else {
        val index = rememberSaveable { mutableIntStateOf(0) }
        val step = if (showGuide.value) GuideStep.entries[index.intValue] else null
        val targets = remember(step) { step?.let(::GuideTargets) }
        val close = {
            guidePrefs.edit().putBoolean("pending", false).apply()
            showGuide.value = false
            index.intValue = 0
        }
        CompositionLocalProvider(
            LocalGuideTargets provides targets,
            LocalReplayGuide provides {
                index.intValue = 0
                guidePrefs.edit().putBoolean("pending", true).apply()
                showGuide.value = true
            }
        ) {
            Box(Modifier.fillMaxSize()) {
                Box(if (targets == null) Modifier else Modifier.clearAndSetSemantics {}) {
                    MainScreenContent(viewModel, pendingIntent, rootTabTransitionsEnabled, step?.tab)
                }
                if (targets != null) FeatureGuide(targets,
                    onPrevious = { index.intValue = (index.intValue - 1).coerceAtLeast(0) },
                    onNext = { if (index.intValue == GuideStep.entries.lastIndex) close() else index.intValue++ },
                    onClose = close)
            }
        }
        LaunchedEffect(viewModel) { viewModel.checkStartupUpdate() }
        val newRelease by viewModel.startupRelease.collectAsState()
        if (!showGuide.value) newRelease?.let { StartupUpdateDialog(it, viewModel::dismissStartupUpdate) }
    }
}

@Composable
private fun rememberPendingNavigationIntent(): MutableState<Intent?> {
    val pending = remember { mutableStateOf<Intent?>(null) }
    val activity = LocalContext.current as? ComponentActivity
    DisposableEffect(activity) {
        val listener = Consumer<Intent> { pending.value = it }
        activity?.addOnNewIntentListener(listener)
        onDispose { activity?.removeOnNewIntentListener(listener) }
    }
    LaunchedEffect(activity) { activity?.intent?.let { pending.value = it } }
    return pending
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainScreenContent(
    viewModel: MainScreenViewModel,
    pendingIntent: MutableState<Intent?>,
    rootTabTransitionsEnabled: Boolean,
    guideTab: TopLevelDestination?
) {
    val isBottomBarPinned = viewModel.isBottomBarPinnedFlow.collectAsState().value
    val manager = rememberNav3TabManager()
    val saveFeedback = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val savedMessage = i18n("journal_saved")
    val entryProvider = remember(manager, savedMessage) {
        nav3EntryProvider(manager) {
            saveFeedback.currentSnackbarData?.dismiss()
            scope.launch { saveFeedback.showSnackbar(savedMessage) }
        }
    }
    val entries = manager.decoratedEntries(entryProvider, guideTab)
    val selectedDestination = guideTab ?: manager.selectedTab
    val isOnMainTabRoot = guideTab != null || manager.isAtRoot()
    val activity = LocalContext.current as? Activity

    val pendingIntentValue = pendingIntent.value
    LaunchedEffect(pendingIntentValue) {
        pendingIntentValue?.let {
            handleNavigationIntent(manager, it)
            pendingIntent.value = null
        }
    }

    val isKeyboardOpenNow = isKeyboardOpen().value
    val rootTabSwipeThresholdPx = with(LocalDensity.current) { 48.dp.toPx() }
    val isBottomBarShown = shouldShowBottomBar(isOnMainTabRoot, isKeyboardOpenNow)
    val backdrop = rememberDockBackdrop()
    val dockPreview = remember { mutableStateOf<Float?>(null) }
    val bottomBarScrollBehavior = rememberBottomBarScrollBehavior {
        shouldShowBottomBar(isOnMainTabRoot, isKeyboardOpenNow)
    }
    val nestedScrollConnection = if (isBottomBarPinned) null else remember(bottomBarScrollBehavior) {
        bottomBarNestedScrollConnection(bottomBarScrollBehavior)
    }
    LaunchedEffect(isOnMainTabRoot, isKeyboardOpenNow, isBottomBarPinned) {
        if (!isOnMainTabRoot || isKeyboardOpenNow || isBottomBarPinned) {
            bottomBarScrollBehavior.state.heightOffset = 0f
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        val barHeightPx = remember { mutableIntStateOf(0) }
        // The dock moves independently so lists don't remeasure their bottom padding on every scroll frame.
        val visibleBarPx = if (isBottomBarShown) barHeightPx.intValue else 0
        CompositionLocalProvider(
            LocalBottomBarNestedScrollConnection provides nestedScrollConnection,
            LocalBottomBarOverlayInsetPx provides visibleBarPx
        ) {
            val tabSelectionRevision = manager.tabSelectionRevision
            WallpaperHost(modifier = Modifier.recordDockBackdrop(if (isBottomBarShown) backdrop else null)) {
                SharedTransitionLayout {
                    CompositionLocalProvider(
                        LocalJournalMotion provides rootTabTransitionsEnabled,
                        LocalJournalSharedScope provides if (rootTabTransitionsEnabled) this else null
                    ) {
                        NavDisplay(
                            entries = entries,
                            onBack = { if (!manager.pop()) activity?.finish() },
                            transitionSpec = navTransitionSpecForDirection(
                                manager.navigationDirection,
                                agoraStyle = rootTabTransitionsEnabled && guideTab == null
                            ),
                            popTransitionSpec = popNavTransitionSpecForDirection(
                                manager.popDirection,
                                agoraStyle = rootTabTransitionsEnabled && guideTab == null
                            ),
                            predictivePopTransitionSpec = predictivePopTransitionSpecForDirection(
                                manager.predictivePopDirection,
                                agoraStyle = rootTabTransitionsEnabled && guideTab == null
                            ),
                            modifier = Modifier
                                .fillMaxSize()
                                // Cancel an in-flight root swipe as soon as a tab transition starts.
                                .pointerInput(
                                    manager,
                                    selectedDestination,
                                    isOnMainTabRoot,
                                    isKeyboardOpenNow,
                                    rootTabTransitionsEnabled,
                                    tabSelectionRevision
                                ) {
                                    if (isOnMainTabRoot && !isKeyboardOpenNow) {
                                        var horizontalDrag = 0f
                                        val tabs = TopLevelDestinations.all
                                        val currentIndex = tabs.indexOf(selectedDestination)
                                        try {
                                            detectHorizontalDragGestures(
                                                onDragStart = { horizontalDrag = 0f },
                                                onHorizontalDrag = { _, dragAmount ->
                                                    horizontalDrag += dragAmount
                                                    if (rootTabTransitionsEnabled) {
                                                        val offset = (-horizontalDrag / rootTabSwipeThresholdPx).coerceIn(-1f, 1f)
                                                        dockPreview.value = (currentIndex + offset).coerceIn(0f, tabs.lastIndex.toFloat())
                                                    }
                                                },
                                                onDragEnd = {
                                                    if (tabSelectionRevision == manager.tabSelectionRevision) {
                                                        when {
                                                            horizontalDrag < -rootTabSwipeThresholdPx && currentIndex < tabs.lastIndex ->
                                                                manager.switchToTab(tabs[currentIndex + 1])
                                                            horizontalDrag > rootTabSwipeThresholdPx && currentIndex > 0 ->
                                                                manager.switchToTab(tabs[currentIndex - 1])
                                                        }
                                                    }
                                                    dockPreview.value = null
                                                },
                                                onDragCancel = { dockPreview.value = null }
                                            )
                                        } finally {
                                            dockPreview.value = null
                                        }
                                    }
                                }
                        )
                    }
                }
            }
        }
        BottomNavigationBar(
            backdrop = backdrop,
            visible = isBottomBarShown,
            selectedDestination = selectedDestination,
            scrollBehavior = bottomBarScrollBehavior,
            isPinned = guideTab != null || isBottomBarPinned,
            motionEnabled = rootTabTransitionsEnabled,
            previewIndex = { dockPreview.value },
            onTabSelected = { destination ->
                dockPreview.value = null
                if (destination == selectedDestination) manager.popToRoot(destination)
                else manager.switchToTab(destination)
            },
            onMeasuredHeightChanged = { barHeightPx.intValue = it },
            modifier = Modifier.align(Alignment.BottomCenter)
        )
        val navigationInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val dockInset = with(LocalDensity.current) { visibleBarPx.toDp() }
        SnackbarHost(saveFeedback, Modifier.align(Alignment.BottomCenter).padding(bottom = maxOf(navigationInset, dockInset)))
    }
}

private fun handleNavigationIntent(manager: Nav3TabManager, intent: Intent) {
    if (handleDeepLink(manager, intent.data)) return
    val target = intent.getStringExtra(EXTRA_NAVIGATE_TO) ?: return
    val experienceId = intent.getIntExtra(EXTRA_EXPERIENCE_ID, -1)
    val substanceName = intent.getStringExtra(EXTRA_SUBSTANCE_NAME)
    when (target) {
        NAV_QUICK_NOTE -> if (experienceId > 0) manager.navigate(QuickTimedNoteRoute(experienceId))
        NAV_TIME_CAPSULE -> manager.navigate(TimeCapsuleRoute)
        NAV_ADD_INGESTION -> manager.navigate(AddIngestionRoute)
        NAV_STATS -> manager.switchToTab(TopLevelDestinations.Stats)
        NAV_SUBSTANCE -> if (!substanceName.isNullOrBlank()) manager.navigate(SubstanceRoute(substanceName))
        NAV_SUBSTANCE_COMPANION -> if (!substanceName.isNullOrBlank()) {
            manager.navigate(SubstanceCompanionRoute(substanceName, null))
        }
        NAV_CHOOSE_ROUTE -> if (!substanceName.isNullOrBlank()) {
            manager.navigate(ChooseRouteOfAddIngestionRoute(substanceName))
        }
    }
}

private fun handleDeepLink(manager: Nav3TabManager, uri: Uri?): Boolean {
    if (uri?.scheme != "journal" || uri.host != "open") return false
    val segments = uri.pathSegments
    val route = segments.firstOrNull() ?: return false
    fun segment(index: Int): String? = segments.getOrNull(index)
    when (route) {
        "journal" -> manager.switchToTab(TopLevelDestinations.Journal)
        "stats" -> manager.switchToTab(TopLevelDestinations.Stats)
        "substances" -> manager.switchToTab(TopLevelDestinations.Substances)
        "safer" -> manager.switchToTab(TopLevelDestinations.Safer)
        "settings" -> manager.switchToTab(TopLevelDestinations.Settings)
        "medication" -> manager.navigate(EnhancedMedicationRoute)
        "substance" -> segment(1)?.let { manager.navigate(SubstanceRoute(it)) }
        "category" -> segment(1)?.let { manager.navigate(CategoryRoute(it)) }
        "experience" -> segment(1)?.toIntOrNull()?.let { manager.navigate(ExperienceRoute(it)) }
        "quick-note" -> segment(1)?.toIntOrNull()?.let { manager.navigate(QuickTimedNoteRoute(it)) }
        "time-capsule" -> manager.navigate(TimeCapsuleRoute)
        "add-ingestion" -> manager.navigate(AddIngestionRoute)
        "choose-route" -> segment(1)?.let { manager.navigate(ChooseRouteOfAddIngestionRoute(it)) }
        "substance-companion" -> segment(1)?.let {
            manager.navigate(SubstanceCompanionRoute(it, uri.getQueryParameter("consumerName")))
        }
        else -> {
            Log.w(TAG, "Ignoring unknown deep link: $uri")
            return false
        }
    }
    return true
}
