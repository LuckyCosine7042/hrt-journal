package org.localjournal.mobile.updates

import com.isaakhanimann.journal.ui.theme.JournalField
import android.Manifest
import android.content.Intent
import android.provider.Settings
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.isaakhanimann.journal.BuildConfig
import com.isaakhanimann.journal.localization.i18n
import com.isaakhanimann.journal.ui.tabs.journal.experience.components.CardWithTitle
import com.isaakhanimann.journal.ui.tabs.settings.SettingsButton
import com.isaakhanimann.journal.ui.utils.rememberOpenLink
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
internal fun AppReleaseSettings() {
    if (androidx.compose.ui.platform.LocalInspectionMode.current) return
    val context = LocalContext.current
    val preferences = remember(context) { appReleasePreferences(context) }
    var source by remember { mutableStateOf(preferences.getString(UPDATES_SOURCE, DEFAULT_UPDATE_SOURCE).orEmpty()) }
    var enabled by remember { mutableStateOf(source.isNotBlank() && preferences.getBoolean(UPDATES_ENABLED, true)) }
    var editSource by rememberSaveable { mutableStateOf(false) }
    var checking by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<AppRelease?>(null) }
    var status by remember { mutableStateOf<String?>(null) }
    val openLink = rememberOpenLink()
    val scope = rememberCoroutineScope()
    var notificationsEnabled by remember { mutableStateOf(NotificationManagerCompat.from(context).areNotificationsEnabled()) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                notificationsEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    fun openNotificationSettings() {
        context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
    }
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed ->
        notificationsEnabled = allowed
        if (!allowed) status = "app_update_notifications_off"
    }

    CardWithTitle(title = i18n("app_updates"), innerPaddingHorizontal = 0.dp) {
        SettingsButton(imageVector = Icons.Outlined.SystemUpdate, text = i18n("app_update_check")) {
            if (source.isBlank()) editSource = true
            else if (!checking) {
                checking = true
                status = null
                result = null
                scope.launch {
                    try {
                        result = fetchAppRelease(source, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE)
                        if (result == null) status = "app_update_current"
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        status = "app_update_failed"
                    } finally {
                        checking = false
                    }
                }
            }
        }
        if (checking) LinearProgressIndicator(Modifier.fillMaxWidth())
        status?.let { Text(i18n(it), Modifier.padding(16.dp), style = MaterialTheme.typography.bodySmall) }
        result?.let { release ->
            Column(Modifier.padding(horizontal = 16.dp)) {
                Text(i18n("app_update_found", mapOf("version" to release.version)))
                TextButton(onClick = { openLink(release.url) }) { Text(i18n("app_update_open")) }
            }
        }
        HorizontalDivider()
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(i18n("app_update_auto"), modifier = Modifier.weight(1f))
            Switch(checked = enabled, enabled = source.isNotBlank(), onCheckedChange = { selected ->
                enabled = selected
                preferences.edit().putBoolean(UPDATES_ENABLED, selected).apply()
                scheduleReleaseChecks(context, selected)
                if (selected && !NotificationManagerCompat.from(context).areNotificationsEnabled()) {
                    if (Build.VERSION.SDK_INT >= 33) notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    else status = "app_update_notifications_off"
                }
            })
        }
        if (enabled && !notificationsEnabled) {
            TextButton(onClick = {
                if (Build.VERSION.SDK_INT >= 33 && status != "app_update_notifications_off")
                    notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                else openNotificationSettings()
            }) { Text(i18n("app_update_enable_notifications")) }
        }
        TextButton(onClick = { editSource = true }, enabled = !checking) { Text(i18n("app_update_source")) }
        Text(i18n("app_update_private"), Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
            style = MaterialTheme.typography.bodySmall)
    }

    if (editSource) ReleaseLinkDialog(
        title = i18n("app_update_source"),
        hint = i18n("app_update_source_hint"),
        initial = source,
        validate = { updateEndpoint(it) != null },
        onClose = { editSource = false },
        onSave = {
            source = it
            result = null
            status = null
            if (it.isBlank()) enabled = false
            preferences.edit().putString(UPDATES_SOURCE, it).putBoolean(UPDATES_ENABLED, enabled).apply()
            scheduleReleaseChecks(context, enabled)
            editSource = false
        }
    )
}

@Composable
internal fun ReleaseLinkDialog(
    title: String,
    hint: String,
    initial: String,
    validate: (String) -> Boolean,
    onClose: () -> Unit,
    onSave: (String) -> Unit,
) {
    var text by rememberSaveable { mutableStateOf(initial) }
    val trimmed = text.trim()
    val valid = trimmed.isEmpty() || validate(trimmed)
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(hint, style = MaterialTheme.typography.bodySmall)
                JournalField(text, { text = it.take(2048) }, modifier = Modifier.fillMaxWidth(),
                    label = { Text("HTTPS") }, isError = !valid, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri))
            }
        },
        confirmButton = { TextButton(enabled = valid, onClick = { onSave(trimmed) }) { Text(i18n("common_confirm")) } },
        dismissButton = { TextButton(onClick = onClose) { Text(i18n("common_cancel")) } },
    )
}