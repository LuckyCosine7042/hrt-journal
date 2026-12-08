package com.isaakhanimann.journal.ui.main

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import com.isaakhanimann.journal.localization.i18n
import com.isaakhanimann.journal.ui.main.navigation.routes.TopLevelDestination
import com.isaakhanimann.journal.ui.main.navigation.routes.TopLevelDestinations as Tabs
import kotlin.math.roundToInt

internal enum class GuideStep(val tab: TopLevelDestination, val titleKey: String, val hintKey: String) {
    Intake(Tabs.Journal, "journal_ingestion", "tour_intake"),
    Calendar(Tabs.Journal, "journal_navigate_to_calendar", "tour_calendar"),
    Search(Tabs.Substances, "search_substances_placeholder", "tour_search"),
    Categories(Tabs.Substances, "search_browse_categories", "tour_categories"),
    Statistics(Tabs.Stats, "stats", "tour_stats"),
    Hormones(Tabs.Hrt, "lab_convert_title", "tour_hrt"),
    Safety(Tabs.Safer, "safety_urgent", "tour_safety"),
    Reminders(Tabs.Settings, "enh_medication_title", "tour_settings")
}

internal class GuideTargets(val step: GuideStep) {
    var control by mutableStateOf<Rect?>(null)
    var tab by mutableStateOf<Rect?>(null)
}

internal val LocalGuideTargets = compositionLocalOf<GuideTargets?> { null }
internal val LocalReplayGuide = staticCompositionLocalOf<() -> Unit> { {} }

@Composable
internal fun Modifier.guideTarget(step: GuideStep): Modifier {
    val targets = LocalGuideTargets.current ?: return this
    if (targets.step != step) return this
    val request = remember(targets) { BringIntoViewRequester() }
    LaunchedEffect(request) { withFrameNanos { }; request.bringIntoView() }
    return bringIntoViewRequester(request).onGloballyPositioned { targets.control = it.boundsInRoot() }
}

@Composable
internal fun Modifier.guideTab(tab: TopLevelDestination): Modifier {
    val targets = LocalGuideTargets.current ?: return this
    if (targets.step.tab != tab) return this
    return onGloballyPositioned { targets.tab = it.boundsInRoot() }
}

@Composable
internal fun FeatureGuide(targets: GuideTargets, onPrevious: () -> Unit, onNext: () -> Unit, onClose: () -> Unit) {
    val step = targets.step
    val first = step.ordinal == 0
    val last = step.ordinal == GuideStep.entries.lastIndex
    BackHandler { if (first) onClose() else onPrevious() }
    var overlayOrigin by remember { mutableStateOf(Offset.Zero) }
    var safeOrigin by remember { mutableStateOf(Offset.Zero) }
    val rings = listOfNotNull(targets.control, targets.tab).filter { it.width > 1 && it.height > 1 }
    val accent = MaterialTheme.colorScheme.primary
    Box(Modifier.fillMaxSize().onGloballyPositioned { overlayOrigin = it.positionInRoot() }) {
        Canvas(Modifier.fillMaxSize().pointerInput(rings, overlayOrigin, step) {
            detectTapGestures { point ->
                if (rings.any { it.inflate(4.dp.toPx()).contains(point + overlayOrigin) }) onNext()
            }
        }) {
            val holes = Path()
            rings.forEach {
                val rect = it.translate(-overlayOrigin).inflate(3.dp.toPx())
                holes.addRoundRect(RoundRect(rect, CornerRadius(12.dp.toPx())))
            }
            clipPath(holes, clipOp = ClipOp.Difference) { drawRect(Color.Black.copy(alpha = .73f)) }
            drawPath(holes, Color.White.copy(alpha = .9f), style = Stroke(3.dp.toPx()))
            drawPath(holes, accent, style = Stroke(1.5.dp.toPx()))
        }
        Layout(
            modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(12.dp).onGloballyPositioned { safeOrigin = it.positionInRoot() },
            content = {
                Surface(shape = MaterialTheme.shapes.extraLarge, tonalElevation = 6.dp, shadowElevation = 8.dp) {
                    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
                        Text("${i18n(if (step.tab == Tabs.Substances) "ui_bottom_library" else step.tab.labelKey)}   ·   ${step.ordinal + 1} / ${GuideStep.entries.size}",
                            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        Text(i18n(step.titleKey), style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.semantics { heading(); liveRegion = LiveRegionMode.Polite })
                        Text(i18n(step.hintKey), Modifier.padding(vertical = 8.dp), style = MaterialTheme.typography.bodyMedium)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            TextButton(onClick = onClose) { Text(i18n("tour_skip")) }
                            Row {
                                if (!first) TextButton(onClick = onPrevious) { Text(i18n("tour_previous")) }
                                Button(onClick = onNext) { Text(i18n(if (last) "common_done" else "common_next")) }
                            }
                        }
                    }
                }
            }
        ) { measurables, constraints ->
            val w = constraints.maxWidth
            val h = constraints.maxHeight
            val width = minOf(w, 360.dp.roundToPx())
            val card = measurables.single().measure(androidx.compose.ui.unit.Constraints(
                minWidth = width, maxWidth = width, maxHeight = h))
            val target = rings.firstOrNull()?.translate(-safeOrigin)
            val dockTop = targets.tab?.top?.minus(safeOrigin.y)?.roundToInt() ?: h
            val gap = 12.dp.roundToPx()
            val below = (target?.bottom?.roundToInt() ?: 0) + gap
            val above = (target?.top?.roundToInt() ?: h) - gap - card.height
            val y = when {
                below + card.height <= dockTop - gap -> below
                above >= 0 -> above
                else -> if ((target?.center?.y ?: 0f) > h / 2f) 0 else h - card.height
            }
            val x = ((target?.center?.x ?: w / 2f) - width / 2f).roundToInt()
            layout(w, h) { card.place(x.coerceIn(0, w - width), y.coerceIn(0, h - card.height)) }
        }
    }
}
