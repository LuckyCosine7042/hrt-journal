package org.localjournal.mobile.appearance

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.isaakhanimann.journal.localization.i18n
import com.isaakhanimann.journal.ui.tabs.settings.SettingsButton

private val LocalWallpaper = staticCompositionLocalOf<WallpaperViewModel?> { null }
internal val LocalHasAppWallpaper = staticCompositionLocalOf { false }

@Composable
internal fun WallpaperHost(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val viewModel: WallpaperViewModel = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val bitmap = state.image
    val background = MaterialTheme.colorScheme.background
    Box(modifier.fillMaxSize()) {
        if (bitmap != null) {
            Image(
                bitmap = remember(bitmap) { bitmap.asImageBitmap() },
                contentDescription = null,
                modifier = Modifier.matchParentSize(),
                contentScale = ContentScale.Crop
            )
            Box(Modifier.matchParentSize().background(background.copy(alpha = .72f)))
        }
        CompositionLocalProvider(
            LocalWallpaper provides viewModel,
            LocalHasAppWallpaper provides (bitmap != null),
            content = content
        )
    }
}

@Composable
internal fun wallpaperScaffoldColor(): Color =
    if (LocalHasAppWallpaper.current) Color.Transparent else MaterialTheme.colorScheme.background

@Composable
internal fun WallpaperSettings() {
    val viewModel = LocalWallpaper.current ?: return
    val state by viewModel.state.collectAsStateWithLifecycle()
    val picker = rememberLauncherForActivityResult(PickVisualMedia()) { uri ->
        if (uri != null) viewModel.setWallpaper(uri)
    }
    if (!state.busy) {
        SettingsButton(
            imageVector = Icons.Outlined.Image,
            text = i18n("settings_wallpaper"),
            onClick = { picker.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly)) }
        )
    }
    Text(
        i18n("settings_wallpaper_description"),
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
        style = MaterialTheme.typography.bodySmall
    )
    if (state.busy || state.failed) {
        Text(
            i18n(if (state.busy) "settings_wallpaper_loading" else "settings_wallpaper_failed"),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
            style = MaterialTheme.typography.bodySmall,
            color = if (state.failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
        )
    }
    if (state.image != null) {
        TextButton(enabled = !state.busy, onClick = viewModel::removeWallpaper) {
            Text(i18n("settings_wallpaper_remove"))
        }
    }
}
