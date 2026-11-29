package com.isaakhanimann.journal.ui.tabs.search.substance.roa.dose

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.isaakhanimann.journal.data.substances.AdministrationRoute
import com.isaakhanimann.journal.data.substances.classes.roa.PersonalDoseScale
import com.isaakhanimann.journal.localization.i18n

@Composable
fun PersonalDoseScaleEditor(
    saved: PersonalDoseScale?,
    substanceName: String,
    route: AdministrationRoute,
    units: String,
    save: (PersonalDoseScale) -> Unit,
    reset: () -> Unit,
) {
    var isEditing by rememberSaveable(substanceName, route) { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        saved?.asRoaDose()?.let { RoaDoseView(it) }
        if (saved == null) {
            Text(i18n("personal_dose_scale_unset"), style = MaterialTheme.typography.bodySmall)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = { isEditing = true }) { Text(i18n("personal_dose_scale_edit")) }
            if (saved != null) TextButton(onClick = reset) { Text(i18n("personal_dose_scale_reset")) }
        }
    }
    if (isEditing) {
        val initial = listOf(saved?.light, saved?.common, saved?.strong, saved?.heavy)
        val bands = listOf("dose_band_light", "dose_band_common", "dose_band_strong", "dose_band_heavy")
        var values by rememberSaveable(substanceName, route) {
            mutableStateOf(ArrayList(initial.map { it?.toString()?.removeSuffix(".0").orEmpty() }))
        }
        val parsed = values.mapNotNull { it.trim().replace(',', '.').toDoubleOrNull() }
        val scale = if (parsed.size == bands.size) {
            PersonalDoseScale(substanceName, route, units, parsed[0], parsed[1], parsed[2], parsed[3])
                .takeIf { it.isValid }
        } else {
            null
        }
        AlertDialog(
            onDismissRequest = { isEditing = false },
            title = { Text(i18n("personal_dose_scale_title")) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(i18n("personal_dose_scale_help"))
                    bands.forEachIndexed { index, band ->
                        OutlinedTextField(
                            modifier = Modifier.fillMaxWidth(),
                            value = values[index],
                            onValueChange = { value ->
                                values = ArrayList(values).apply { set(index, value) }
                            },
                            label = { Text(i18n(band)) },
                            suffix = { Text(units) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                        )
                    }
                    if (values.all { it.isNotBlank() } && scale == null) {
                        Text(i18n("personal_dose_scale_invalid"), color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = scale != null,
                    onClick = {
                        scale?.let(save)
                        isEditing = false
                    }
                ) { Text(i18n("common_save")) }
            },
            dismissButton = {
                TextButton(onClick = { isEditing = false }) { Text(i18n("common_cancel")) }
            }
        )
    }
}
