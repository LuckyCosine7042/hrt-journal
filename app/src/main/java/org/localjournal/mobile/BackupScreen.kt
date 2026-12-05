package org.localjournal.mobile

import com.isaakhanimann.journal.ui.theme.JournalField
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.localjournal.mobile.storage.MedicationRepository
import org.localjournal.mobile.storage.RestorePreview
import java.io.ByteArrayOutputStream

private const val maximumBackupBytes = 16 * 1024 * 1024

@Composable
internal fun BackupScreen(repo: MedicationRepository) {
    val context = LocalContext.current
    val copy = remember(context) { EnhancedText(context) }
    val scope = rememberCoroutineScope()
    var password by remember { mutableStateOf("") }
    var readyToWrite by remember { mutableStateOf<ByteArray?>(null) }
    var preview by remember { mutableStateOf<RestorePreview?>(null) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }

    fun execute(action: suspend () -> Unit) {
        busy = true
        message = ""
        scope.launch {
            try { action() }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { message = copy.label("操作未完成。请检查口令、文件格式和可用空间。") }
            finally { busy = false }
        }
    }

    val write = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        val bytes = readyToWrite
        readyToWrite = null
        if (uri != null && bytes != null) execute {
            withContext(Dispatchers.IO) {
                checkNotNull(context.contentResolver.openOutputStream(uri, "wt")).use { it.write(bytes) }
            }
            message = copy.label("加密备份已写入所选位置。")
        }
    }
    suspend fun read(uri: Uri): ByteArray = withContext(Dispatchers.IO) {
        checkNotNull(context.contentResolver.openInputStream(uri)).use { input ->
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(32 * 1024)
            while (true) {
                val size = input.read(buffer)
                if (size < 0) break
                require(output.size() <= maximumBackupBytes - size)
                output.write(buffer, 0, size)
            }
            output.toByteArray()
        }
    }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) execute {
            val secret = password.toCharArray()
            password = ""
            try { preview = repo.prepareRestore(read(uri), secret) }
            finally { secret.fill('\u0000') }
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(copy.label("本地加密备份"), style = MaterialTheme.typography.headlineMedium)
        Text(copy.label("备份包含用药计划与服药历史。体验和摄入记录请使用设置中的原版备份。重复的用药计划会以停用状态导入。"))
        JournalField(password, { password = it }, Modifier.fillMaxWidth(), label = { Text(copy.label("独立备份口令")) },
            visualTransformation = PasswordVisualTransformation(), singleLine = true, enabled = !busy,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password))
        Button(enabled = !busy && readyToWrite == null && password.isNotEmpty(), onClick = {
            execute {
                val secret = password.toCharArray()
                password = ""
                try {
                    readyToWrite = repo.encryptedSnapshot(secret).also { require(it.size <= maximumBackupBytes) }
                    write.launch("medication-backup.jmlb")
                } finally { secret.fill('\u0000') }
            }
        }) { Text(copy.label("导出加密文件")) }
        OutlinedButton(enabled = !busy && password.isNotEmpty(), onClick = { open.launch(arrayOf("*/*")) }) {
            Text(copy.label("选择本应用备份并预览"))
        }
        if (busy) CircularProgressIndicator()
        if (message.isNotBlank()) Text(message)
    }
    preview?.let { data ->
        AlertDialog(onDismissRequest = { preview = null }, title = { Text(copy.label("合并恢复")) }, text = {
            Text(copy.label("文件包含 {schedules} 条药物计划和 {events} 条服药历史。已有记录将保留。", mapOf("schedules" to (data.medicationCount).toString(), "events" to (data.eventCount).toString())))
        }, confirmButton = { TextButton({
            preview = null
            execute {
                val added = repo.restore(data)
                message = copy.label("恢复完成，新增 {count} 条记录。", mapOf("count" to (added).toString()))
                try { Reminders.refresh(context, repo) }
                catch (e: CancellationException) { throw e }
                catch (_: Exception) { message += copy.label(" 提醒重排失败，请重新打开应用。") }
            }
        }) { Text(copy.label("确认合并")) } }, dismissButton = { TextButton({ preview = null }) { Text(copy.label("取消")) } })
    }
}
