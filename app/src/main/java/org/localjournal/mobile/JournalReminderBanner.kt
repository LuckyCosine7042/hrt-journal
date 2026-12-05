package org.localjournal.mobile

import com.isaakhanimann.journal.ui.theme.JournalCard
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import org.localjournal.mobile.hrt.hasHrtPlanDose
import com.isaakhanimann.journal.localization.i18n
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.delay
import org.localjournal.mobile.storage.MedicationRepository

@Composable
internal fun JournalReminderBanner(open: () -> Unit, material: ReminderMaterialViewModel = hiltViewModel()) {
    val context = LocalContext.current
    val repo = remember(context) { MedicationRepository.open(context) }
    val plans by repo.medications.collectAsStateWithLifecycle(emptyList())
    val history by repo.history.collectAsStateWithLifecycle(emptyList())
    val now by produceState(System.currentTimeMillis()) {
        while (true) {
            delay(30_000)
            value = System.currentTimeMillis()
        }
    }
    val zone = ZoneId.systemDefault()
    val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    val answered = remember(history, today) { history.filter { it.occurrence == today.toString() }.map { it.medicationId }.toSet() }
    val (hrtPlans, hrtDoses) = material.hrtAlerts.collectAsStateWithLifecycle(emptyList<org.localjournal.mobile.hrt.HrtPlan>() to emptyList()).value
    val midnight = today.atStartOfDay(zone).toInstant().toEpochMilli()
    val hrtDue = hrtPlans.sumOf { plan ->
        plan.occurrences(midnight, now, zone).count { !hasHrtPlanDose(plan, it, hrtDoses) }
    }
    val standardDue = plans.count { plan ->
        plan.active && plan.id !in answered &&
            scheduledAt(plan, today, zone)?.let { it in plan.scheduleFrom..now } == true
    }
    val due = standardDue + hrtDue
    if (due != 0) {
        JournalCard(onClick = open, modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp)) {
            Column(Modifier.padding(14.dp)) {
                Text(i18n("enh_alarm_title"), style = MaterialTheme.typography.titleMedium)
                Text(i18n("reminder_pending_count", mapOf("count" to due.toString())))
            }
        }
    }
}
