package com.isaakhanimann.journal.ui.main

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.isaakhanimann.journal.localization.i18n

@Composable
internal fun FeatureGuide(onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(i18n("guide_title")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                for (section in listOf("stats", "journal", "substances", "hrt_title", "safer_use_title", "settings")) {
                    Column {
                        Text(i18n(section), style = MaterialTheme.typography.titleSmall)
                        Text(i18n("guide_$section"), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text(i18n("common_done")) } }
    )
}
