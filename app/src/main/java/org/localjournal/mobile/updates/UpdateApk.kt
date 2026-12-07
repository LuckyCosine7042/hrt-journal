package org.localjournal.mobile.updates

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.pm.PackageInfoCompat
import java.io.File
import java.io.IOException
import java.net.URI
import java.security.MessageDigest
import javax.net.ssl.HttpsURLConnection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

private val downloadLock = Mutex()
private const val MAX_APK_BYTES = 256L * 1024 * 1024

private fun openApk(uri: URI): HttpsURLConnection {
    var target = uri
    repeat(6) {
        val connection = target.toURL().openConnection() as HttpsURLConnection
        try {
            connection.connectTimeout = 15_000
            connection.readTimeout = 30_000
            connection.instanceFollowRedirects = false
            connection.setRequestProperty("Accept-Encoding", "identity")
            when (connection.responseCode) {
                200 -> return connection
                301, 302, 303, 307, 308 -> {
                    val next = connection.getHeaderField("Location") ?: throw IOException("Missing redirect")
                    target = secureUri(target.resolve(next).toString()) ?: throw IOException("Invalid redirect")
                }
                else -> throw IOException("HTTP ${connection.responseCode}")
            }
        } catch (e: Exception) {
            connection.disconnect()
            throw e
        }
        connection.disconnect()
    }
    throw IOException("Too many redirects")
}

@Suppress("DEPRECATION")
private fun signers(info: PackageInfo) = if (Build.VERSION.SDK_INT >= 28)
    info.signingInfo?.apkContentsSigners?.toSet().orEmpty() else info.signatures?.toSet().orEmpty()

@Suppress("DEPRECATION")
private fun verifyApk(context: Context, file: File, release: AppRelease): Boolean {
    val digest = MessageDigest.getInstance("SHA-256")
    file.inputStream().use { input ->
        val buffer = ByteArray(64 * 1024)
        while (true) {
            val size = input.read(buffer)
            if (size < 0) break
            digest.update(buffer, 0, size)
        }
    }
    val hash = digest.digest().joinToString("") { "%02x".format(it) }
    if (hash != release.sha256) return false
    val flags = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES
    val pm = context.packageManager
    val archive = pm.getPackageArchiveInfo(file.path, flags) ?: return false
    val installed = pm.getPackageInfo(context.packageName, flags)
    val version = PackageInfoCompat.getLongVersionCode(archive)
    val signedBy = signers(installed)
    return archive.packageName == installed.packageName && archive.versionName == release.version &&
        version > PackageInfoCompat.getLongVersionCode(installed) &&
        (release.code == null || version == release.code.toLong()) &&
        signedBy.isNotEmpty() && signers(archive) == signedBy
}

internal suspend fun prepareUpdate(context: Context, release: AppRelease, progress: (Int?) -> Unit = {}): File =
    withContext(Dispatchers.IO) {
        downloadLock.withLock {
            val address = requireNotNull(release.apkUrl?.let(::secureUri))
            val hash = requireNotNull(release.sha256)
            require(hash.matches(Regex("[0-9a-f]{64}")))
            val dir = File(context.cacheDir, "updates")
            val verified = File(dir, "verified").apply { mkdirs() }
            val apk = File(verified, "$hash.apk")
            if (apk.isFile && verifyApk(context, apk, release)) return@withLock apk
            // Only completed archives are exposed by the provider. A retry replaces a partial transfer.
            val partial = File(dir, "pending.apk")
            val connection = openApk(address)
            try {
                val length = connection.contentLengthLong
                require(length <= MAX_APK_BYTES)
                var total = 0L
                var lastPercent = -1
                connection.inputStream.use { input ->
                    partial.outputStream().buffered().use { output ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val n = input.read(buffer)
                            if (n < 0) break
                            total += n
                            require(total <= MAX_APK_BYTES)
                            output.write(buffer, 0, n)
                            if (length > 0) {
                                val percent = (100 * total / length).toInt().coerceAtMost(99)
                                if (percent != lastPercent) {
                                    lastPercent = percent
                                    progress(percent)
                                }
                            }
                        }
                    }
                }
                if (total == 0L || (length >= 0 && total != length)) throw IOException("Incomplete APK")
                require(verifyApk(context, partial, release)) { "Update verification failed" }
                if (!partial.renameTo(apk)) throw IOException("Cannot save update")
                verified.listFiles()?.filter { it != apk && it.extension == "apk" }?.forEach { it.delete() }
                apk
            } finally {
                connection.disconnect()
                partial.delete()
            }
        }
    }
