package com.isaakhanimann.journal.ui.utils

import android.provider.Settings
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

@Composable
fun JournalAmbientBackground(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val highContrast = remember(context) {
        runCatching { Settings.Secure.getInt(context.contentResolver, "high_text_contrast_enabled", 0) == 1 }
            .getOrDefault(false)
    }
    if (highContrast) return
    val dark = isSystemInDarkTheme()
    val primary = MaterialTheme.colorScheme.primary.copy(alpha = if (dark) 0.14f else 0.12f)
    val accent = MaterialTheme.colorScheme.tertiary.copy(alpha = if (dark) 0.11f else 0.085f)
    val glow = remember(primary, accent) {
        Modifier.drawWithCache {
            val top = Offset(size.width * 0.15f, size.height * 0.12f)
            val lower = Offset(size.width * 0.93f, size.height * 0.70f)
            val topRadius = (size.minDimension * 0.75f).coerceAtLeast(1f)
            val lowerRadius = (size.minDimension * 0.55f).coerceAtLeast(1f)
            val topBrush = Brush.radialGradient(listOf(primary, Color.Transparent), top, topRadius)
            val lowerBrush = Brush.radialGradient(listOf(accent, Color.Transparent), lower, lowerRadius)
            onDrawBehind {
                drawCircle(topBrush, topRadius, top)
                drawCircle(lowerBrush, lowerRadius, lower)
            }
        }
    }
    Spacer(modifier.fillMaxSize().then(glow))
}
