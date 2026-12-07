package org.localjournal.mobile.updates

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.isaakhanimann.journal.localization.i18n
import com.isaakhanimann.journal.ui.theme.JournalTheme
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json

// A private notification target can install the cached, verified update even if the network is offline.
class UpdateActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val release = intent.getStringExtra("release")?.let {
            runCatching { Json.decodeFromString<AppRelease>(it) }.getOrNull()
        }
        if (release == null || !appReleasePreferences(this).getBoolean(UPDATES_ENABLED, true) ||
            intent.getStringExtra("source") != configuredUpdateSource(this)) {
            finish()
            return
        }
        setContent { JournalTheme { StartupUpdateDialog(release, onDismiss = ::finish) } }
    }

    companion object {
        internal fun intent(context: Context, release: AppRelease, source: String) =
            Intent(context, UpdateActivity::class.java)
                .putExtra("release", Json.encodeToString(release))
                .putExtra("source", source)
    }
}

@Composable
internal fun StartupUpdateDialog(release: AppRelease, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    var attempt by remember { mutableIntStateOf(0) }
    var apk by remember(release) { mutableStateOf<File?>(null) }
    var percent by remember { mutableStateOf<Int?>(null) }
    var failed by remember { mutableStateOf(false) }
    var autoInstall by rememberSaveable(release.version) { mutableStateOf(true) }
    var allowed by remember { mutableStateOf(context.packageManager.canRequestPackageInstalls()) }
    val hasAsset = release.apkUrl != null && release.sha256 != null
    val permissions = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        allowed = context.packageManager.canRequestPackageInstalls()
        autoInstall = allowed
    }
    fun install(file: File) {
        try {
            if (!context.packageManager.canRequestPackageInstalls()) {
                allowed = false
                permissions.launch(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}")))
            } else {
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                context.startActivity(Intent(Intent.ACTION_VIEW)
                    .setDataAndType(uri, "application/vnd.android.package-archive")
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
            }
        } catch (_: android.content.ActivityNotFoundException) {
            failed = true
        } catch (_: SecurityException) {
            failed = true
        }
    }
    LaunchedEffect(release, attempt) {
        if (!hasAsset) return@LaunchedEffect
        failed = false
        apk = null
        percent = null
        try {
            apk = prepareUpdate(context.applicationContext, release) { percent = it }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            failed = true
        }
    }
    LaunchedEffect(apk, lifecycle, autoInstall, allowed) {
        if (lifecycle == Lifecycle.State.RESUMED && autoInstall && apk != null && allowed) {
            autoInstall = false
            install(requireNotNull(apk))
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(i18n("app_update_found", mapOf("version" to release.version))) },
        text = {
            Column {
                when {
                    !hasAsset -> Text(i18n("app_update_no_asset"))
                    failed -> Text(i18n("app_update_transfer_failed"))
                    apk == null -> {
                        Text(i18n("app_update_downloading") + (percent?.let { "  $it%" } ?: ""))
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                    }
                    !allowed -> Text(i18n("app_update_permission"))
                    else -> Text(i18n("app_update_ready"))
                }
            }
        },
        confirmButton = {
            if (failed) TextButton(onClick = { autoInstall = true; attempt++ }) { Text(i18n("app_update_retry")) }
            else apk?.let { file ->
                TextButton(onClick = { install(file) }) { Text(i18n(if (allowed) "app_update_install" else "app_update_allow")) }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(i18n("app_update_later")) } }
    )
}
