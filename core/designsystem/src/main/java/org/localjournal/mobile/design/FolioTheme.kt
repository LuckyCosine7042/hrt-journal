package org.localjournal.mobile.design

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object Space {
    val small = 8.dp
    val regular = 16.dp
    val page = 24.dp
}

private val light = lightColorScheme(primary = Color(0xFF24665C), onPrimary = Color.White,
    background = Color(0xFFFBF8F1), surface = Color(0xFFFBF8F1), onSurface = Color(0xFF202A26))
private val dark = darkColorScheme(primary = Color(0xFF91D3C3), background = Color(0xFF141B18),
    surface = Color(0xFF141B18), onSurface = Color(0xFFE4E8E1))
private val type = Typography(headlineMedium = TextStyle(fontFamily = FontFamily.Serif, fontSize = 30.sp),
    titleLarge = TextStyle(fontFamily = FontFamily.Serif, fontSize = 24.sp))

@Composable
fun FolioTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) dark else light, typography = type, content = content)
}
