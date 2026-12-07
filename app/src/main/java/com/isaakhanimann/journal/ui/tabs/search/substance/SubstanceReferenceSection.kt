package com.isaakhanimann.journal.ui.tabs.search.substance

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.isaakhanimann.journal.data.substances.classes.SubstanceReferenceGroup
import com.isaakhanimann.journal.localization.i18n
import com.isaakhanimann.journal.ui.theme.horizontalPadding

@Composable
internal fun SubstanceReferenceSection(
    substanceName: String,
    references: List<SubstanceReferenceGroup>,
    openLink: (String) -> Unit,
) {
    if (references.isEmpty()) return
    var expanded by rememberSaveable(substanceName) { mutableStateOf(false) }
    SectionWithTitle(title = "") {
        TextButton(
            onClick = { expanded = !expanded },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = i18n("substance_reference_title"),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium
            )
            Icon(
                imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                contentDescription = i18n(if (expanded) "substance_reference_collapse" else "substance_reference_expand")
            )
        }
        if (expanded) {
            references.forEach { group ->
                HorizontalDivider()
                Column(
                    modifier = Modifier.padding(horizontal = horizontalPadding, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    group.facts.forEach { (label, value) ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = i18n("substance_fact_$label"),
                                modifier = Modifier.weight(.38f),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(text = value, modifier = Modifier.weight(.62f), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    if ("half_life" in group.facts) {
                        Text(
                            text = i18n("substance_reference_half_life_note"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(onClick = { openLink(group.url) }) {
                        Text(i18n("substance_ref_${group.label}"))
                    }
                    if (group.label == "targets") {
                        TextButton(onClick = { openLink("https://creativecommons.org/licenses/by-sa/4.0/") }) {
                            Text("CC BY-SA 4.0")
                        }
                    }
                }
            }
        }
    }
}
