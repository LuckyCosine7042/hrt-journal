package org.localjournal.mobile.updates

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import com.isaakhanimann.journal.BuildConfig
import com.isaakhanimann.journal.localization.i18n
import com.isaakhanimann.journal.ui.utils.rememberOpenLink

@Composable
internal fun StartupUpdateDialog(release: AppRelease, onDismiss: () -> Unit) {
    val openLink = rememberOpenLink()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(i18n("app_update_found", mapOf("version" to release.version))) },
        text = { Text(i18n("app_update_startup_message", mapOf("version" to BuildConfig.VERSION_NAME))) },
        confirmButton = {
            TextButton(onClick = {
                onDismiss()
                openLink(release.url)
            }) { Text(i18n("app_update_open")) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(i18n("app_update_later")) }
        }
    )
}
