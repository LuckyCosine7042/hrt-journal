package com.isaakhanimann.journal.ui.tabs.search.custom

import com.isaakhanimann.journal.ui.theme.JournalField
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import com.isaakhanimann.journal.ui.tabs.journal.experience.timeline.normalStroke
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.isaakhanimann.journal.data.substances.classes.roa.RoaKineticCurve
import com.isaakhanimann.journal.localization.i18n

class CustomCurveInputs {
    var half by mutableStateOf("")
    var peak by mutableStateOf("")
    val halfHours get() = half.trim().replace(',', '.').toDoubleOrNull()
    val peakHours get() = peak.trim().replace(',', '.').toDoubleOrNull()
    val curve by derivedStateOf {
        val halfValue = halfHours ?: return@derivedStateOf null
        val peakValue = peakHours ?: return@derivedStateOf null
        RoaKineticCurve.fromTiming(peakValue, halfValue, 0.0)
    }
    val isValid get() = (half.isBlank() && peak.isBlank()) || curve != null
}

@Composable
internal fun CustomCurveFields(inputs: CustomCurveInputs) {
    val color = MaterialTheme.colorScheme.primary
    Column(Modifier.fillMaxWidth().padding(vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(i18n("curve_custom"), style = MaterialTheme.typography.titleLarge)
        Text(i18n("curve_model_note"), style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            JournalField(inputs.half, { inputs.half = it }, Modifier.weight(1f),
                label = { Text(i18n("curve_half")) }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
            JournalField(inputs.peak, { inputs.peak = it }, Modifier.weight(1f),
                label = { Text(i18n("curve_peak")) }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
        }
        if (!inputs.isValid) Text(i18n("curve_input_error"), color = MaterialTheme.colorScheme.error)
        inputs.curve?.let { curve ->
            Canvas(Modifier.fillMaxWidth().height(90.dp)) {
                val span = curve.points.last().seconds
                val path = Path()
                curve.points.forEachIndexed { i, point ->
                    val x = size.width * point.seconds / span
                    val y = size.height * (0.95f - .90f * point.fractionOfPeak)
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                drawPath(path, color, style = normalStroke)
            }
        }
    }
}
