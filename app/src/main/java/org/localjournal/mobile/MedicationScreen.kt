package org.localjournal.mobile

import android.Manifest
import android.app.AlarmManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.isaakhanimann.journal.data.substances.repositories.SubstanceRepository
import com.isaakhanimann.journal.ui.tabs.settings.combinations.UserPreferences
import com.isaakhanimann.journal.data.room.experiences.ExperienceRepository
import org.localjournal.mobile.hrt.HrtState
import org.localjournal.mobile.hrt.hrtJournalEntries
import org.localjournal.mobile.hrt.hasHrtPlanDose
import kotlinx.coroutines.flow.combine
import com.isaakhanimann.journal.localization.i18n
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import org.localjournal.mobile.storage.MedicationRepository
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@HiltViewModel
internal class ReminderMaterialViewModel @Inject constructor(
    val substances: SubstanceRepository,
    preferences: UserPreferences,
    journal: ExperienceRepository,
) : ViewModel() {
    val hrtAlerts = combine(
        preferences.hrtStateFlow.catch { emit(HrtState()) },
        journal.getAllIngestionsWithCustomUnitsFlow(),
    ) { state, entries ->
        val plans = state.plans.filter { it.alert && it.enabled }
        plans to hrtJournalEntries(entries, plans.map { it.name }.toSet()).mapNotNull { it.dose }
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
internal fun MedicationScreen(repo: MedicationRepository, onBrowseSubstances: () -> Unit, onBackup: () -> Unit,
    onHrt: () -> Unit,
    material: ReminderMaterialViewModel = hiltViewModel()) {
    val context = LocalContext.current
    val copy = remember(context) { EnhancedText(context) }
    val scope = rememberCoroutineScope()
    var info by remember { mutableStateOf("") }
    val medicationFlow = remember(repo) { repo.medications.catch { info = copy.label("无法读取本地药物记录。") } }
    val medications by medicationFlow.collectAsStateWithLifecycle(emptyList())
    val history by repo.history.collectAsStateWithLifecycle(emptyList())
    var page by remember { mutableIntStateOf(0) }
    val now by produceState(System.currentTimeMillis()) {
        while (true) {
            delay(15_000)
            value = System.currentTimeMillis()
        }
    }
    val zone = ZoneId.systemDefault()
    val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    val alarm = context.getSystemService(AlarmManager::class.java)
    var notificationsEnabled by remember { mutableStateOf(false) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        notificationsEnabled = Reminders.canNotify(context)
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        notificationsEnabled = Reminders.canNotify(context)
        info = if (granted) copy.label("通知权限已启用。") else copy.label("通知权限未授权，仍可在应用内记录。")
    }

    fun displayName(key: String): String {
        val name = reminderDisplayName(key)
        return if (reminderIsCustom(key)) name else material.substances.getDisplayName(name)
    }

    fun change(action: suspend () -> String) {
        scope.launch {
            try { info = action() }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { info = copy.label("操作失败，请稍后重试。") }
        }
    }

    Column(Modifier.fillMaxSize()) {
        SecondaryScrollableTabRow(page, edgePadding = 12.dp) {
            listOf(i18n("substance_reminder_plans"), copy.label("服药历史")).forEachIndexed { i, title ->
                Tab(page == i, { page = i }, text = { Text(title) })
            }
        }
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (info.isNotBlank()) item { Text(info, color = MaterialTheme.colorScheme.primary) }
            when (page) {
                0 -> {
                    item {
                        ElevatedCard {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(i18n("reminder_visibility"), style = MaterialTheme.typography.titleLarge)
                                Text(i18n(if (notificationsEnabled) "reminder_enabled" else "reminder_disabled"))
                                val tested = i18n("reminder_test_sent")
                                val blocked = i18n("reminder_disabled")
                                Button(onClick = {
                                    info = if (Reminders.sendTest(context)) tested else blocked
                                }) { Text(i18n("reminder_test")) }
                                TextButton(onClick = { context.startActivity(Reminders.settingsIntent(context)) }) {
                                    Text(i18n("reminder_settings"))
                                }
                                TextButton(onClick = onHrt) { Text(i18n("hrt_plans")) }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(copy.label("每天的计划"), style = MaterialTheme.typography.titleLarge)
                        Text(copy.label("提醒采用设备当地时间。到次日仍未确认的计划会在对账时记为漏服，最多回补近 90 天。"))
                        if (Build.VERSION.SDK_INT >= 33) TextButton({ permission.launch(Manifest.permission.POST_NOTIFICATIONS) }) {
                            Text(copy.label("允许用药通知"))
                        }
                        if (Build.VERSION.SDK_INT >= 31 && !alarm.canScheduleExactAlarms()) {
                            Text(copy.label("当前使用近似提醒，系统可能延迟通知。"))
                            TextButton({ runCatching {
                                context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                                    Uri.parse("package:${context.packageName}")))
                            } }) { Text(copy.label("精确提醒权限")) }
                        }
                        Button(onBrowseSubstances) { Text(i18n("substance_reminder_browse")) }
                        TextButton(onBackup) { Text(copy.label("用药备份")) }
                    }
                    if (medications.none { it.active }) item { Text(i18n("substance_reminder_empty")) }
                    items(medications.filter { it.active }, key = { it.id }) { med ->
                        val record = history.firstOrNull { it.medicationId == med.id && it.occurrence == today.toString() }
                        val due = scheduledAt(med, today, zone)
                        OutlinedCard {
                            Column(Modifier.fillMaxWidth().padding(14.dp)) {
                                Text(displayName(med.drug), style = MaterialTheme.typography.titleMedium)
                                Text(med.minute?.let { copy.label("每日 ") + LocalTime.of(it / 60, it % 60) } ?: copy.label("仅手动记录"))
                                when {
                                    record != null -> Text(if (record.status == "TAKEN") copy.label("今天已服用") else copy.label("今天已记漏服"))
                                    else -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button({ change {
                                            val saved = repo.recordMedication(med.id, today.toString(), "TAKEN")
                                            Reminders.refresh(context, repo)
                                            if (saved) copy.label("已记录服用。") else copy.label("该日已有记录或计划已失效。")
                                        } }) { Text(copy.label("确认服用")) }
                                        if (due != null && due >= med.scheduleFrom && now >= due) OutlinedButton({ change {
                                            val saved = repo.recordMedication(med.id, today.toString(), "MISSED")
                                            Reminders.refresh(context, repo)
                                            if (saved) copy.label("已记录漏服。") else copy.label("该日已有记录或计划已失效。")
                                        } }) { Text(copy.label("记为漏服")) }
                                    }
                                }
                                if (record == null && due != null && due < med.scheduleFrom) {
                                    Text(copy.label("从下一次计划开始提醒，今天也可手动确认。"))
                                }
                                TextButton({ change {
                                    repo.pauseMedication(med.id)
                                    Reminders.refresh(context, repo)
                                    copy.label("已停用，历史仍可查看。")
                                } }) { Text(copy.label("停用此计划")) }
                            }
                        }
                    }
                }
                1 -> {
                    if (history.isEmpty()) item { Text(copy.label("暂无服药历史。")) }
                    items(history, key = { it.medicationId + it.occurrence }) { event ->
                        val date = Instant.ofEpochMilli(event.recordedAt).atZone(zone)
                            .format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))
                        val name = medications.firstOrNull { it.id == event.medicationId }?.drug?.let(::displayName) ?: copy.label("本地药物")
                        ListItem(headlineContent = { Text("$name · ${if (event.status == "TAKEN") copy.label("已服用") else copy.label("漏服")}") },
                            supportingContent = { Text(copy.label("计划日期 {day} · 记录于 {time}", mapOf("day" to (event.occurrence).toString(), "time" to (date).toString()))) })
                    }
                }
            }
        }
    }
}
