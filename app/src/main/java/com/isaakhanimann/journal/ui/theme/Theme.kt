/*
 * Copyright (c) 2022. Isaak Hanimann.
 * This file is part of PsychonautWiki Journal.
 *
 * PsychonautWiki Journal is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or (at
 * your option) any later version.
 *
 * PsychonautWiki Journal is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with PsychonautWiki Journal.  If not, see https://www.gnu.org/licenses/gpl-3.0.en.html.
 */

package com.isaakhanimann.journal.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.toArgb
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.materialkolor.hct.Hct
import com.materialkolor.scheme.SchemeTonalSpot
import com.materialkolor.toColorScheme
import androidx.compose.foundation.shape.RoundedCornerShape

private val JournalShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

private val baseTypography = Typography()
private val JournalTypography = baseTypography.copy(
    headlineLarge = baseTypography.headlineLarge.copy(fontSize = 38.sp, lineHeight = 44.sp,
        fontWeight = FontWeight.ExtraBold, letterSpacing = (-1.25).sp),
    headlineMedium = baseTypography.headlineMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.65).sp),
    headlineSmall = baseTypography.headlineSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.35).sp),
    titleLarge = baseTypography.titleLarge.copy(fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.35).sp),
    titleMedium = baseTypography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
    labelLarge = baseTypography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
    labelSmall = baseTypography.labelSmall.copy(letterSpacing = 0.sp)
)

private val LightColors = lightColorScheme(
    primary = md_theme_light_primary,
    onPrimary = md_theme_light_onPrimary,
    primaryContainer = md_theme_light_primaryContainer,
    onPrimaryContainer = md_theme_light_onPrimaryContainer,
    secondary = md_theme_light_secondary,
    onSecondary = md_theme_light_onSecondary,
    secondaryContainer = md_theme_light_secondaryContainer,
    onSecondaryContainer = md_theme_light_onSecondaryContainer,
    tertiary = md_theme_light_tertiary,
    onTertiary = md_theme_light_onTertiary,
    tertiaryContainer = md_theme_light_tertiaryContainer,
    onTertiaryContainer = md_theme_light_onTertiaryContainer,
    error = md_theme_light_error,
    errorContainer = md_theme_light_errorContainer,
    onError = md_theme_light_onError,
    onErrorContainer = md_theme_light_onErrorContainer,
    background = md_theme_light_background,
    onBackground = md_theme_light_onBackground,
    surface = md_theme_light_surface,
    onSurface = md_theme_light_onSurface,
    surfaceVariant = md_theme_light_surfaceVariant,
    onSurfaceVariant = md_theme_light_onSurfaceVariant,
    outline = md_theme_light_outline,
    inverseOnSurface = md_theme_light_inverseOnSurface,
    inverseSurface = md_theme_light_inverseSurface,
    inversePrimary = md_theme_light_inversePrimary,
    surfaceTint = md_theme_light_surfaceTint,
    outlineVariant = md_theme_light_outlineVariant,
    scrim = md_theme_light_scrim
)

private val DarkColors = darkColorScheme(
    primary = md_theme_dark_primary,
    onPrimary = md_theme_dark_onPrimary,
    primaryContainer = md_theme_dark_primaryContainer,
    onPrimaryContainer = md_theme_dark_onPrimaryContainer,
    secondary = md_theme_dark_secondary,
    onSecondary = md_theme_dark_onSecondary,
    secondaryContainer = md_theme_dark_secondaryContainer,
    onSecondaryContainer = md_theme_dark_onSecondaryContainer,
    tertiary = md_theme_dark_tertiary,
    onTertiary = md_theme_dark_onTertiary,
    tertiaryContainer = md_theme_dark_tertiaryContainer,
    onTertiaryContainer = md_theme_dark_onTertiaryContainer,
    error = md_theme_dark_error,
    errorContainer = md_theme_dark_errorContainer,
    onError = md_theme_dark_onError,
    onErrorContainer = md_theme_dark_onErrorContainer,
    background = md_theme_dark_background,
    onBackground = md_theme_dark_onBackground,
    surface = md_theme_dark_surface,
    onSurface = md_theme_dark_onSurface,
    surfaceVariant = md_theme_dark_surfaceVariant,
    onSurfaceVariant = md_theme_dark_onSurfaceVariant,
    outline = md_theme_dark_outline,
    inverseOnSurface = md_theme_dark_inverseOnSurface,
    inverseSurface = md_theme_dark_inverseSurface,
    inversePrimary = md_theme_dark_inversePrimary,
    surfaceTint = md_theme_dark_surfaceTint,
    outlineVariant = md_theme_dark_outlineVariant,
    scrim = md_theme_dark_scrim
)

val horizontalPadding = 10.dp
val verticalPaddingCards = 4.dp
val minimumTouchTargetHeight = 48.dp
val mainTabHorizontalPadding = 16.dp
val mainTabContentSpacing = 8.dp

private fun seedColorScheme(seed: androidx.compose.ui.graphics.Color, darkTheme: Boolean): ColorScheme =
    SchemeTonalSpot(Hct.fromInt(seed.toArgb()), darkTheme, 0.0).toColorScheme()

private val JournalLight = LightColors.copy(
    primary = Color(0xFFB51D49),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDAE2),
    onPrimaryContainer = Color(0xFF480D2E),
    tertiary = Color(0xFF3D625E),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFCCE9E0),
    onTertiaryContainer = Color(0xFF112D28),
    background = Color(0xFFF6F6F8),
    onBackground = Color(0xFF19191D),
    surface = Color(0xFFF6F6F8),
    onSurface = Color(0xFF19191D),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFFEBEBF0),
    surfaceContainerHigh = Color(0xFFE9E5F2),
    surfaceContainerHighest = Color(0xFFE1DCEB),
    surfaceVariant = Color(0xFFEAE5F0),
    onSurfaceVariant = Color(0xFF565660),
    outline = Color(0xFF81768D),
    outlineVariant = Color(0xFFDAD4E3),
    surfaceTint = Color(0xFFB51D49)
)

private val JournalDark = DarkColors.copy(
    primary = Color(0xFFFF829D),
    onPrimary = Color(0xFF521032),
    primaryContainer = Color(0xFF552333),
    onPrimaryContainer = Color(0xFFFFD9E9),
    tertiary = Color(0xFFA4D0C3),
    onTertiary = Color(0xFF173B33),
    tertiaryContainer = Color(0xFF29463F),
    onTertiaryContainer = Color(0xFFC8EADE),
    background = Color(0xFF0D0D10),
    onBackground = Color(0xFFF6F5F8),
    surface = Color(0xFF0D0D10),
    onSurface = Color(0xFFF6F5F8),
    surfaceContainerLowest = Color(0xFF100F17),
    surfaceContainerLow = Color(0xFF1C1C21),
    surfaceContainer = Color(0xFF29292F),
    surfaceContainerHigh = Color(0xFF322C41),
    surfaceContainerHighest = Color(0xFF3B3548),
    surfaceVariant = Color(0xFF373040),
    onSurfaceVariant = Color(0xFFC7C6CE),
    outline = Color(0xFFA398AC),
    outlineVariant = Color(0xFF45454E),
    surfaceTint = Color(0xFFFF829D)
)

@Composable
internal fun journalTint(): Brush {
    val primary = MaterialTheme.colorScheme.primaryContainer
    val accent = MaterialTheme.colorScheme.tertiary
    val surface = MaterialTheme.colorScheme.surface
    return remember(primary, accent, surface) {
        Brush.linearGradient(listOf(lerp(surface, primary, 0.32f), surface, lerp(surface, accent, 0.10f)))
    }
}

@Composable
fun JournalTheme(themePalette: String? = null, content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val default = if (dark) JournalDark else JournalLight
    val colors = remember(themePalette, dark) {
        if (themePalette == null) default else {
            val seed = runCatching { Color(android.graphics.Color.parseColor(themePalette)) }.getOrDefault(default.primary)
            seedColorScheme(seed, dark)
        }
    }
    MaterialTheme(colorScheme = colors, typography = JournalTypography, shapes = JournalShapes, content = content)
}
