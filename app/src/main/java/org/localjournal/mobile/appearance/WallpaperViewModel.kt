package org.localjournal.mobile.appearance

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.AtomicFile
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import coil.imageLoader
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.request.SuccessResult
import coil.size.Precision
import coil.size.Scale
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal data class WallpaperState(
    val image: Bitmap? = null,
    val busy: Boolean = true,
    val failed: Boolean = false
)

@HiltViewModel
internal class WallpaperViewModel @Inject constructor(
    @ApplicationContext private val context: Context
) : ViewModel() {
    private val wallpaper = AtomicFile(File(context.noBackupFilesDir, "app-wallpaper.webp"))
    private val _state = MutableStateFlow(WallpaperState())
    val state = _state.asStateFlow()

    init {
        loadImage {
            try {
                wallpaper.openRead().use { BitmapFactory.decodeStream(it) }
            } catch (_: FileNotFoundException) {
                null
            }
        }
    }

    fun setWallpaper(uri: Uri) {
        if (_state.value.busy) return
        loadImage {
            require(uri.scheme == ContentResolver.SCHEME_CONTENT)
            val request = ImageRequest.Builder(context)
                .data(uri)
                .size(1600)
                .scale(Scale.FIT)
                .precision(Precision.EXACT)
                .allowHardware(false)
                .memoryCachePolicy(CachePolicy.DISABLED)
                .diskCachePolicy(CachePolicy.DISABLED)
                .networkCachePolicy(CachePolicy.DISABLED)
                .build()
            val result = context.imageLoader.execute(request) as? SuccessResult
                ?: throw IOException("Unable to decode wallpaper")
            val bitmap = result.drawable.toBitmap()
            val stream = wallpaper.startWrite()
            try {
                @Suppress("DEPRECATION")
                if (!bitmap.compress(Bitmap.CompressFormat.WEBP, 88, stream)) {
                    throw IOException("Unable to encode wallpaper")
                }
                wallpaper.finishWrite(stream)
            } catch (failure: Exception) {
                wallpaper.failWrite(stream)
                throw failure
            }
            bitmap
        }
    }

    fun removeWallpaper() {
        if (_state.value.busy) return
        loadImage {
            wallpaper.delete()
            if (wallpaper.baseFile.exists()) throw IOException("Unable to remove wallpaper")
            null
        }
    }

    private fun loadImage(block: suspend () -> Bitmap?) {
        _state.value = _state.value.copy(busy = true, failed = false)
        viewModelScope.launch {
            try {
                val image = withContext(Dispatchers.IO) { block() }
                _state.value = WallpaperState(image = image, busy = false)
            } catch (failure: CancellationException) {
                throw failure
            } catch (_: Exception) {
                _state.value = _state.value.copy(busy = false, failed = true)
            }
        }
    }
}
