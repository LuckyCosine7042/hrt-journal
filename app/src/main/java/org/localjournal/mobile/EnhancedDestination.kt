package org.localjournal.mobile

import com.isaakhanimann.journal.ui.theme.JournalTopBar
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.isaakhanimann.journal.localization.i18n
import com.isaakhanimann.journal.localization.i18nOrDefault
import org.localjournal.mobile.storage.MedicationRepository

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun EnhancedDestination(
    title: String,
    onBack: () -> Unit,
    content: @Composable (MedicationRepository) -> Unit,
) {
    val context = LocalContext.current.applicationContext
    val repository = remember(context) { MedicationRepository.open(context) }
    Scaffold(contentWindowInsets = WindowInsets(0, 0, 0, 0), topBar = {
        JournalTopBar(
            title = { Text(i18n(title), style = MaterialTheme.typography.titleLarge) },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = i18nOrDefault("back", "Back"))
                }
            }
        )
    }) { padding ->
        Box(Modifier.padding(padding)) { content(repository) }
    }
}
