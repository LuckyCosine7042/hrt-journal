package org.localjournal.mobile.updates

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.isaakhanimann.journal.BuildConfig
import com.isaakhanimann.journal.localization.I18n
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException

internal const val UPDATES_ENABLED = "enabled"
internal const val UPDATES_SOURCE = "source"
internal const val DEFAULT_UPDATE_SOURCE =
    "https://raw.githubusercontent.com/LuckyCosine7042/hrt-journal-updates/main/update.json"
private const val LAST_NOTICE = "last_notification"
private const val WORK_NAME = "journal_release_check"
private const val CHANNEL_ID = "app_releases"
private const val NOTICE_ID = 92017

internal fun appReleasePreferences(context: Context) =
    context.getSharedPreferences("app_release_options", Context.MODE_PRIVATE)

internal fun configuredUpdateSource(context: Context): String =
    appReleasePreferences(context).getString(UPDATES_SOURCE, DEFAULT_UPDATE_SOURCE).orEmpty()

internal fun restoreReleaseChecks(context: Context) {
    val preferences = appReleasePreferences(context)
    val source = configuredUpdateSource(context)
    if (source.isNotBlank() && preferences.getBoolean(UPDATES_ENABLED, true)) {
        scheduleReleaseChecks(context, true)
    }
}

internal fun scheduleReleaseChecks(context: Context, enabled: Boolean) {
    val scheduler = WorkManager.getInstance(context)
    if (!enabled) {
        scheduler.cancelUniqueWork(WORK_NAME)
        context.getSystemService(NotificationManager::class.java).cancel(NOTICE_ID)
        return
    }
    val request = PeriodicWorkRequestBuilder<AppUpdateWorker>(12, TimeUnit.HOURS)
        .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
        .build()
    scheduler.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
}

class AppUpdateWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        val preferences = appReleasePreferences(applicationContext)
        val source = preferences.getString(UPDATES_SOURCE, DEFAULT_UPDATE_SOURCE).orEmpty()
        if (!preferences.getBoolean(UPDATES_ENABLED, true) || source.isBlank()) return Result.success()
        return try {
            val release = fetchAppRelease(source, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE)
            if (!preferences.getBoolean(UPDATES_ENABLED, true) || preferences.getString(UPDATES_SOURCE, DEFAULT_UPDATE_SOURCE) != source)
                return Result.success()
            if (release == null) {
                applicationContext.getSystemService(NotificationManager::class.java).cancel(NOTICE_ID)
            } else {
                if (release.apkUrl == null || release.sha256 == null) return Result.success()
                prepareUpdate(applicationContext, release)
                if (!preferences.getBoolean(UPDATES_ENABLED, true) || configuredUpdateSource(applicationContext) != source)
                    return Result.success()
                val token = "$source\n${release.code ?: release.version}\n${release.url}"
                if (preferences.getString(LAST_NOTICE, null) != token && showNotification(release, source)) {
                    preferences.edit().putString(LAST_NOTICE, token).apply()
                }
            }
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (_: IOException) {
            if (runAttemptCount < 2) Result.retry() else Result.success()
        } catch (_: IllegalArgumentException) {
            Result.success()
        }
    }

    private fun showNotification(release: AppRelease, source: String): Boolean {
        val context = applicationContext
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return false
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL_ID, I18n.translate(context, "app_updates"), NotificationManager.IMPORTANCE_DEFAULT))
        if (manager.getNotificationChannel(CHANNEL_ID)?.importance == NotificationManager.IMPORTANCE_NONE) return false
        val open = UpdateActivity.intent(context, release, source)
        val action = PendingIntent.getActivity(context, NOTICE_ID, open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        return try {
            manager.notify(NOTICE_ID, NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.stat_sys_download_done)
                .setContentTitle(I18n.translate(context, "app_update_found", mapOf("version" to release.version)))
                .setContentText(I18n.translate(context, "app_update_ready"))
                .setContentIntent(action)
                .setAutoCancel(true)
                .build())
            true
        } catch (_: SecurityException) {
            false
        }
    }
}
