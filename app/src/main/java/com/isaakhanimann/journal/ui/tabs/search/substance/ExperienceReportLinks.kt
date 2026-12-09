package com.isaakhanimann.journal.ui.tabs.search.substance

import android.net.Uri
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.isaakhanimann.journal.localization.i18n
import com.isaakhanimann.journal.ui.theme.horizontalPadding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
private data class ExperienceLinks(
    val reports: List<Int> = emptyList(),
    val ask: List<Int> = emptyList(),
    val refs: List<Int> = emptyList(),
    val referenceSubject: String? = null,
)

private enum class ExperienceSource(val label: String, val path: String) {
    Reports("experience_link_reports", "experiences/exp.php"),
    Questions("experience_link_questions", "ask/ask.php"),
    References("experience_link_references", "references/refs_view.php"),
}

@Composable
internal fun ExperienceReportLinks(substanceName: String, openLink: (String) -> Unit) {
    val assets = LocalContext.current.assets
    val links by produceState<ExperienceLinks?>(null, assets, substanceName) {
        value = null
        value = withContext(Dispatchers.IO) {
            assets.open("substance_experience_links.json").bufferedReader().use {
                Json.decodeFromString<Map<String, ExperienceLinks>>(it.readText())[substanceName]
            }
        }
    }
    val sources = links ?: return
    SectionWithTitle(title = i18n("experience_link_title")) {
        Column(Modifier.fillMaxWidth().padding(horizontal = horizontalPadding, vertical = 8.dp)) {
            Text(i18n("experience_link_notice"), style = MaterialTheme.typography.bodySmall)
            key(substanceName) {
                SourceLinks(ExperienceSource.Reports, sources.reports, openLink)
                SourceLinks(ExperienceSource.Questions, sources.ask, openLink)
                SourceLinks(ExperienceSource.References, sources.refs, openLink, sources.referenceSubject)
            }
        }
    }
}

@Composable
private fun SourceLinks(
    source: ExperienceSource,
    ids: List<Int>,
    openLink: (String) -> Unit,
    referenceSubject: String? = null,
) {
    if (ids.isEmpty()) return
    var expanded by rememberSaveable { mutableStateOf(false) }
    val label = i18n(source.label)
    TextButton(onClick = { expanded = !expanded }) {
        Text("$label (${ids.size})  ${if (expanded) "▴" else "▾"}")
    }
    if (expanded) ids.forEach { id ->
        val subjectParam = referenceSubject?.let { "&S=${Uri.encode(it)}" }.orEmpty()
        TextButton(onClick = { openLink("https://www.erowid.org/${source.path}?ID=$id$subjectParam") }) {
            Text("Erowid · $label #$id")
        }
    }
}
