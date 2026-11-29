package org.localjournal.mobile

import android.Manifest
import android.app.TimePickerDialog
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.isaakhanimann.journal.localization.i18n
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import org.localjournal.mobile.storage.MedicationRepository
import java.time.LocalTime

@Composable
internal fun SubstanceReminderCard(
    reminderKey: String,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val repository = remember(context) { MedicationRepository.open(context) }
    val scope = rememberCoroutineScope()
    var error by remember(reminderKey) { mutableStateOf(false) }
    var denied by remember(reminderKey) { mutableStateOf(false) }
    var saving by remember(reminderKey) { mutableStateOf(false) }
    val flow = remember(repository) { repository.medications.catch { error = true } }
    val plans by flow.collectAsStateWithLifecycle(emptyList())
    val existing = plans.firstOrNull { it.active && it.drug == reminderKey }
    val minute = existing?.minute
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        denied = !it
    }

    fun save(time: Int?) {
        if (saving) return
        saving = true
        error = false
        scope.launch {
            try {
                repository.setDailyReminder(reminderKey, time)
                Reminders.refresh(context, repository)
                if (time != null && Build.VERSION.SDK_INT >= 33 &&
                    context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                ) {
                    permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: Exception) {
                error = true
            } finally {
                saving = false
            }
        }
    }

    Card(modifier = modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(i18n("substance_reminder_title"), style = MaterialTheme.typography.titleMedium)
            if (minute != null) {
                val time = LocalTime.of(minute / 60, minute % 60)
                Text(i18n("substance_reminder_daily", mapOf("time" to time.toString())))
            }
            TextButton(enabled = !saving, onClick = {
                val selected = minute?.let { LocalTime.of(it / 60, it % 60) } ?: LocalTime.now()
                TimePickerDialog(context, { _, hour, min -> save(hour * 60 + min) },
                    selected.hour, selected.minute, true).show()
            }) {
                Text(i18n(if (minute == null) "substance_reminder_add" else "substance_reminder_edit"))
            }
            if (minute != null) {
                TextButton(enabled = !saving, onClick = { save(null) }) { Text(i18n("substance_reminder_stop")) }
            }
            if (denied) Text(i18n("substance_reminder_permission"))
            if (error) Text(i18n("substance_reminder_error"), color = MaterialTheme.colorScheme.error)
        }
    }
}
