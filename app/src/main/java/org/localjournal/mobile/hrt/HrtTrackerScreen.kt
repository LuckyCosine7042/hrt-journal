package org.localjournal.mobile.hrt

import com.isaakhanimann.journal.ui.main.GuideStep
import com.isaakhanimann.journal.ui.main.guideTarget
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.graphicsLayer
import com.isaakhanimann.journal.ui.theme.LocalJournalMotion
import com.isaakhanimann.journal.ui.theme.journalSettleEasing
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.isaakhanimann.journal.ui.utils.administrationRouteKey
import com.isaakhanimann.journal.localization.i18nOrDefault
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.isaakhanimann.journal.data.substances.classes.Substance
import com.isaakhanimann.journal.localization.i18n
import com.isaakhanimann.journal.ui.main.MainTabTopAppBar
import com.isaakhanimann.journal.ui.main.bottomBarNestedScroll
import com.isaakhanimann.journal.ui.main.bottomBarOverlayDp
import com.isaakhanimann.journal.ui.utils.getStringOfPattern
import com.isaakhanimann.journal.ui.utils.rememberOpenLink
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class TrackerPage(val labelKey: String) {
    Overview("hrt_overview"), Log("hrt_log"), Plans("hrt_plans"),
    Labs("hrt_labs"), Converter("lab_convert_tab"), Stock("hrt_stock"), Data("hrt_data")
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
internal fun HrtTrackerScreen(
    openIntake: (Int) -> Unit,
    openReminders: () -> Unit,
    openData: () -> Unit,
    viewModel: HrtViewModel = hiltViewModel(),
) {
    val journal by viewModel.journal.collectAsStateWithLifecycle()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val doses = remember(journal) { journal.mapNotNull { it.dose } }
    val zone = ZoneId.systemDefault()
    val now by produceState(System.currentTimeMillis()) {
        while (true) {
            delay(30_000)
            value = System.currentTimeMillis()
        }
    }
    var page by rememberSaveable { mutableStateOf(TrackerPage.Overview) }
    var editor by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    var injectionId by rememberSaveable { mutableStateOf<Int?>(null) }
    var whatIf by remember { mutableStateOf<HrtPlan?>(null) }
    var busy by remember { mutableStateOf(false) }
    val listState = key(page) { rememberLazyListState() }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val genericError = i18n("hrt_operation_failed")
    val savedLabel = i18n("hrt_saved")
    val duplicateLabel = i18n("hrt_duplicate")
    val importSaved = i18n("hrt_import_saved")

    fun update(action: suspend () -> String) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                val message = action()
                editor = null
                busy = false
                snackbar.showSnackbar(message)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                busy = false
                snackbar.showSnackbar(genericError)
            }
        }
    }

    val midnight = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    val dayStart = midnight.atStartOfDay(zone).toInstant().toEpochMilli()
    val dayEnd = midnight.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1
    val today = remember(state.plans, dayStart, dayEnd, zone) {
        state.plans.flatMap { plan -> plan.occurrences(dayStart, dayEnd, zone).map { plan to it } }.sortedBy { it.second }
    }
    val due = remember(today, doses, now) {
        today.filter { (plan, time) -> time <= now && !hasHrtPlanDose(plan, time, doses) }
    }
    val overlay = bottomBarOverlayDp()
    val toolbar = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val openLink = rememberOpenLink()
    val openModel = { openLink(HRT_MODEL_URL); Unit }

    Scaffold(
        containerColor = org.localjournal.mobile.appearance.wallpaperScaffoldColor(),
        modifier = Modifier.bottomBarNestedScroll().nestedScroll(toolbar.nestedScrollConnection),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            MainTabTopAppBar(title = i18n("hrt_title"), scrollBehavior = toolbar, actions = {
                IconButton(onClick = openReminders) {
                    Icon(Icons.Outlined.NotificationsActive, contentDescription = i18n("enh_alarm_title"))
                }
            })
        },
        snackbarHost = { SnackbarHost(snackbar, Modifier.padding(bottom = overlay)) }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            FlowRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TrackerPage.entries.forEach { section ->
                    val selected = page == section
                    TextButton(onClick = { page = section }, modifier = (if (section == TrackerPage.Converter) Modifier.guideTarget(GuideStep.Hormones) else Modifier).semantics { this.selected = selected },
                        colors = ButtonDefaults.textButtonColors(
                            containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                            contentColor = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)) {
                        Text(i18n(section.labelKey), style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
            val motion = LocalJournalMotion.current
            val entrance = remember { Animatable(1f) }
            var shownPage by remember { mutableStateOf(page) }
            LaunchedEffect(page, motion) {
                val pageChanged = shownPage != page
                shownPage = page
                if (motion && pageChanged) {
                    entrance.snapTo(.84f)
                    entrance.animateTo(1f, tween(300, easing = journalSettleEasing))
                } else {
                    entrance.snapTo(1f)
                }
            }
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxWidth().weight(1f).graphicsLayer { alpha = entrance.value },
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp + overlay)
            ) {
                when (page) {
                    TrackerPage.Overview -> {
                        item {
                            TrackerCard {
                                Text(i18n("hrt_overview_title"), style = MaterialTheme.typography.titleLarge)
                                Text(i18n("hrt_overview_note", mapOf("count" to journal.size.toString())))
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = { editor = "dose" }) {
                                        Icon(Icons.Outlined.Add, null)
                                        Text(i18n("hrt_entry"))
                                    }
                                    OutlinedButton(onClick = { selectedId = null; editor = "lab" }) { Text(i18n("hrt_add_lab")) }
                                }
                            }
                        }
                        item {
                            HrtCharts(doses, state, now, whatIf, onWhatIf = { editor = "whatIf" },
                                clearWhatIf = { whatIf = null }, onWeight = { editor = "weight" },
                                onIdentifyInjection = { page = TrackerPage.Log }, onReference = { openLink(HRT_IM_EVIDENCE_URL) })
                        }
                        if (due.isNotEmpty()) {
                            item {
                                OutlinedCard {
                                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(i18n("hrt_due", mapOf("count" to due.size.toString())), style = MaterialTheme.typography.titleMedium)
                                        TextButton(onClick = { page = TrackerPage.Plans }) { Text(i18n("hrt_plans")) }
                                    }
                                }
                            }
                        }
                        if (state.stock.any { remainingHrtStock(it, doses, now) <= it.lowMg }) {
                            item { TextButton(onClick = { page = TrackerPage.Stock }) { Text(i18n("hrt_low_stock")) } }
                        }
                        item { TextButton(onClick = openModel) { Text(i18n("hrt_model_source")) } }
                    }
                    TrackerPage.Log -> {
                        item {
                            TrackerCard {
                                Text(i18n("hrt_log"), style = MaterialTheme.typography.titleLarge)
                                Button(onClick = { editor = "dose" }) { Text(i18n("hrt_entry")) }
                                if (journal.isEmpty()) Text(i18n("hrt_no_records"))
                            }
                        }
                        items(journal, key = { it.record.id }) { entry ->
                            val record = entry.record
                            val details = listOfNotNull(
                                entry.dose?.let { "${displayHrtNumber(it.amount)} ${it.units}" } ?: record.dose?.let { "${displayHrtNumber(it)} ${record.units.orEmpty()}" },
                                i18nOrDefault(administrationRouteKey(record.administrationRoute), record.administrationRoute.displayText),
                                hrtDate(record.time.toEpochMilli())
                            ).joinToString(" · ")
                            Card(onClick = { openIntake(record.id) }, shape = MaterialTheme.shapes.extraLarge,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                                ListItem(
                                    colors = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
                                    headlineContent = { Text(viewModel.substances.getDisplayName(record.substanceName)) },
                                    supportingContent = {
                                        Column {
                                            Text(details)
                                            record.notes?.takeIf { it.isNotBlank() }?.let { Text(it) }
                                            injectionModelNotice(record.substanceName, record.administrationRoute)?.let { Text(i18n(it)) }
                                            if (canIdentifyHrtInjection(record.substanceName, record.administrationRoute)) {
                                                TextButton(onClick = { injectionId = record.id; editor = "injectionForm" }) {
                                                    Text(i18n("hrt_confirm_ester"))
                                                }
                                            } else if (entry.dose == null || (!entry.dose.patchRate && entry.dose.massMg == null)) {
                                                Text(i18n("hrt_model_missing_mass"))
                                            }
                                        }
                                    },
                                )
                            }
                        }
                    }
                    TrackerPage.Plans -> {
                        item {
                            TrackerCard {
                                Text(i18n("hrt_plans"), style = MaterialTheme.typography.titleLarge)
                                Button(onClick = { selectedId = null; editor = "plan" }) { Text(i18n("hrt_add_plan")) }
                            }
                        }
                        if (today.isNotEmpty()) item { Text(i18n("hrt_today"), style = MaterialTheme.typography.titleLarge) }
                        items(today, key = { (plan, time) -> "${plan.id}:$time" }) { (plan, time) ->
                            val logged = hasHrtPlanDose(plan, time, doses)
                            TrackerCard {
                                Text(viewModel.substances.getDisplayName(plan.name), style = MaterialTheme.typography.titleMedium)
                                Text("${hrtDate(time)} · ${displayHrtNumber(plan.amountMg)} mg")
                                if (logged) Text(i18n("hrt_today_logged"))
                                else if (time <= now) Button(enabled = !busy, onClick = {
                                    update { if (viewModel.addDoses(listOf(plan.dose(time))) != 0) savedLabel else duplicateLabel }
                                }) { Text(i18n("hrt_log_scheduled")) }
                            }
                        }
                        items(state.plans, key = { it.id }) { plan ->
                            val next = remember(plan, now, zone) { plan.occurrences(now + 1, now + 366 * HRT_DAY_MS, zone).firstOrNull() }
                            TrackerCard {
                                Text(viewModel.substances.getDisplayName(plan.name), style = MaterialTheme.typography.titleMedium)
                                Text(i18n("hrt_plan_interval", mapOf(
                                    "days" to plan.everyDays.toString(),
                                    "times" to plan.minutes.joinToString(" / ", transform = ::clockMinute)
                                )))
                                if (next != null) Text(i18n("hrt_next", mapOf("time" to hrtDate(next))))
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(i18n("hrt_plan_enabled"))
                                    Switch(checked = plan.enabled, enabled = !busy, onCheckedChange = { enabled ->
                                        update {
                                            viewModel.persistPlans(state.plans.map { if (it.id == plan.id) it.copy(enabled = enabled) else it })
                                            savedLabel
                                        }
                                    })
                                    TextButton(onClick = { selectedId = plan.id; editor = "plan" }) { Text(i18n("hrt_edit")) }
                                }
                            }
                        }
                    }
                    TrackerPage.Labs -> {
                        item {
                            TrackerCard {
                                Text(i18n("hrt_labs"), style = MaterialTheme.typography.titleLarge)
                                Text(i18n("hrt_lab_note"), style = MaterialTheme.typography.bodyMedium)
                                Button(onClick = { selectedId = null; editor = "lab" }) { Text(i18n("hrt_add_lab")) }
                            }
                        }
                        items(state.labs.sortedByDescending { it.time }, key = { it.id }) { lab ->
                            TrackerCard {
                                Text("${lab.channel.label} · ${displayHrtNumber(lab.amount)} ${lab.units}", style = MaterialTheme.typography.titleMedium)
                                Text(hrtDate(lab.time))
                                TextButton(onClick = { selectedId = lab.id; editor = "lab" }) { Text(i18n("hrt_edit")) }
                            }
                        }
                    }
                    TrackerPage.Converter -> {
                        item {
                            HrtLevelSummary(
                                state.labs,
                                now,
                                openLabs = { page = TrackerPage.Labs },
                                openConverter = { scope.launch { listState.scrollToItem(1) } },
                            )
                        }
                        item { HormoneConverterCard(state.labs, now) }
                    }
                    TrackerPage.Stock -> {
                        item {
                            TrackerCard {
                                Text(i18n("hrt_stock"), style = MaterialTheme.typography.titleLarge)
                                Text(i18n("hrt_stock_note"), style = MaterialTheme.typography.bodyMedium)
                                Button(onClick = { selectedId = null; editor = "stock" }) { Text(i18n("hrt_add_stock")) }
                            }
                        }
                        items(state.stock, key = { it.id }) { stock ->
                            val remaining = remainingHrtStock(stock, doses, now)
                            TrackerCard {
                                Text(viewModel.substances.getDisplayName(stock.name), style = MaterialTheme.typography.titleMedium)
                                Text(i18n("hrt_stock_remaining", mapOf("amount" to displayHrtNumber(remaining))))
                                if (remaining <= stock.lowMg) Text(i18n("hrt_low_stock"), color = MaterialTheme.colorScheme.error)
                                TextButton(onClick = { selectedId = stock.id; editor = "stock" }) { Text(i18n("hrt_edit")) }
                            }
                        }
                    }
                    TrackerPage.Data -> {
                        item {
                            TrackerCard {
                                Text(i18n("hrt_backup_title"), style = MaterialTheme.typography.titleMedium)
                                Text(i18n("hrt_backup_note"))
                                Button(onClick = openData) { Text(i18n("settings_app_data")) }
                                HrtImportButton(
                                    catalog = viewModel.catalog, enabled = !busy,
                                    onConfirm = { imported ->
                                        update {
                                            val added = viewModel.addDoses(imported.doses)
                                            viewModel.updateState { current -> current.copy(
                                                labs = (current.labs + imported.labs).distinctBy { listOf(it.channel, it.amount, it.units, it.time) },
                                                weightKg = current.weightKg ?: imported.weight
                                            ) }
                                            importSaved.replace("{count}", added.toString())
                                        }
                                    }
                                )
                            }
                        }
                        item {
                            TrackerCard {
                                Text(i18n("hrt_model_parameters"), style = MaterialTheme.typography.titleMedium)
                                Text(i18n("hrt_model_params_note"))
                                TextButton(onClick = { editor = "weight" }) { Text(i18n("hrt_weight")) }
                                TextButton(onClick = { editor = "parameters" }) { Text(i18n("hrt_edit")) }
                                TextButton(onClick = openModel) { Text(i18n("hrt_model_source")) }
                            }
                        }
                    }
                }
            }
        }
    }

    fun close() { if (!busy) editor = null }
    when (editor) {
        "dose" -> HrtDoseEditor(viewModel.catalog, busy, ::close) { dose, note ->
            update { if (viewModel.addDoses(listOf(dose), note) != 0) savedLabel else duplicateLabel }
        }
        "injectionForm" -> injectionId?.let { id ->
            key(id) {
                HrtInjectionFormEditor(viewModel.catalog, busy, ::close) { ester ->
                    update { viewModel.identifyEstradiolInjection(id, ester); savedLabel }
                }
            }
        }
        "weight" -> HrtWeightEditor(state.weightKg, busy, ::close) { weight ->
            update { viewModel.updateState { it.copy(weightKg = weight) }; savedLabel }
        }
        "parameters" -> HrtParameterEditor(state.parameters, busy, ::close) { parameters ->
            update { viewModel.updateState { it.copy(parameters = parameters) }; savedLabel }
        }
        "plan", "whatIf" -> {
            val trial = editor == "whatIf"
            val original = if (trial) whatIf else state.plans.firstOrNull { it.id == selectedId }
            HrtPlanEditor(viewModel.catalog, original, trial, busy, ::close, save = { plan ->
                if (trial) { whatIf = plan; editor = null }
                else update {
                    viewModel.persistPlans(state.plans.filterNot { it.id == plan.id } + plan)
                    savedLabel
                }
            }, remove = original?.let { old ->
                { if (trial) { whatIf = null; editor = null }
                  else update { viewModel.persistPlans(state.plans.filterNot { it.id == old.id }); savedLabel } }
            })
        }
        "lab" -> {
            val original = state.labs.firstOrNull { it.id == selectedId }
            HrtLabEditor(original, busy, ::close, save = { lab ->
                update { viewModel.updateState { it.copy(labs = it.labs.filterNot { it.id == lab.id } + lab) }; savedLabel }
            }, remove = original?.let { old ->
                { update { viewModel.updateState { it.copy(labs = it.labs.filterNot { it.id == old.id }) }; savedLabel } }
            })
        }
        "stock" -> {
            val original = state.stock.firstOrNull { it.id == selectedId }
            HrtStockEditor(viewModel.catalog, original, busy, ::close, save = { stock ->
                update { viewModel.updateState { it.copy(stock = it.stock.filterNot { it.id == stock.id } + stock) }; savedLabel }
            }, remove = original?.let { old ->
                { update { viewModel.updateState { it.copy(stock = it.stock.filterNot { it.id == old.id }) }; savedLabel } }
            })
        }
    }
}

internal fun hasHrtPlanDose(plan: HrtPlan, time: Long, doses: List<HrtDose>): Boolean =
    doses.any { it.name == plan.name && it.route == plan.route &&
        it.massMg?.let { mass -> kotlin.math.abs(mass - plan.amountMg) <= plan.amountMg * 1e-9 } == true && kotlin.math.abs(time - it.time) < 30 * 60_000 }

internal fun hrtDate(value: Long): String = Instant.ofEpochMilli(value).getStringOfPattern("yyyy-MM-dd HH:mm")
internal fun clockMinute(value: Int) = java.time.LocalTime.of(value / 60, value % 60).toString()
internal fun displayHrtNumber(value: Double) = java.text.DecimalFormat("0.##").format(value)

@Composable
internal fun TrackerCard(content: @Composable ColumnScope.() -> Unit) {
    Card(shape = MaterialTheme.shapes.extraLarge, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}
