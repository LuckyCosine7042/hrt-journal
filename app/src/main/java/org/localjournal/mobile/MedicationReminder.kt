package org.localjournal.mobile

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import com.isaakhanimann.journal.MainActivity
import com.isaakhanimann.journal.R
import com.isaakhanimann.journal.data.room.experiences.ExperienceRepository
import com.isaakhanimann.journal.localization.I18n
import com.isaakhanimann.journal.ui.tabs.settings.combinations.UserPreferences
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.localjournal.mobile.hrt.HRT_DAY_MS
import org.localjournal.mobile.hrt.hasHrtPlanDose
import org.localjournal.mobile.hrt.toHrtDose
import org.localjournal.mobile.storage.MedicationRepository
import org.localjournal.mobile.storage.PersonalMedication

internal fun scheduledAt(med: PersonalMedication, date: LocalDate, zone: ZoneId): Long? =
    med.minute?.let { date.atTime(it / 60, it % 60).atZone(zone).toInstant().toEpochMilli() }

@EntryPoint
@InstallIn(SingletonComponent::class)
interface MedicationReminderAccess {
    fun reminderPreferences(): UserPreferences
    fun reminderJournal(): ExperienceRepository
}

internal object Reminders {
    private const val fire = "org.localjournal.mobile.REMIND"
    private const val snoozeAction = "org.localjournal.mobile.SNOOZE"
    private const val snoozeFire = "org.localjournal.mobile.SNOOZE_FIRE"
    private const val channel = "medication_alerts_v2"
    private const val nextKey = "scheduled"
    private const val notificationTag = "enhanced_medication"
    private val lock = Mutex()

    private fun token(context: Context, action: String, code: Int, at: Long = 0) =
        PendingIntent.getBroadcast(
            context, code,
            Intent(context, MedicationReminderReceiver::class.java).setAction(action).putExtra(nextKey, at),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    private fun schedule(context: Context, at: Long, action: String, code: Int) {
        val manager = context.getSystemService(AlarmManager::class.java)
        val pending = token(context, action, code, at)
        if (Build.VERSION.SDK_INT < 31 || manager.canScheduleExactAlarms()) {
            try {
                manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
                return
            } catch (_: SecurityException) {
                // Access can be withdrawn while the app is in the background.
            }
        }
        manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
    }

    suspend fun refresh(context: Context, repo: MedicationRepository, actual: Long? = null, snoozed: Boolean = false) =
        lock.withLock {
            repo.settleMissed()
            val now = System.currentTimeMillis()
            val zone = ZoneId.systemDefault()
            val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
            val midnight = today.atStartOfDay(zone).toInstant().toEpochMilli()
            val active = repo.allMedications().filter { it.active && it.minute != null }
            val dailyDue = active.mapNotNull { med ->
                val due = scheduledAt(med, today, zone) ?: return@mapNotNull null
                due.takeIf { it >= med.scheduleFrom && repo.isUnrecorded(med.id, today.toString()) }
            }

            val services = EntryPointAccessors.fromApplication(context.applicationContext, MedicationReminderAccess::class.java)
            val plans = try {
                services.reminderPreferences().hrtStateFlow.first().plans.filter { it.enabled && it.alert }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                emptyList()
            }
            val hrtLogs = services.reminderJournal()
                .listPersonalIntakes(plans.map { it.name }.toSet(), midnight - 1_800_000, now)
                .mapNotNull { it.toHrtDose() }
            val hrtToday = plans.flatMap { plan ->
                plan.occurrences(midnight, now, zone).filterNot { hasHrtPlanDose(plan, it, hrtLogs) }
            }
            val due = dailyDue.filter { it <= now } + hrtToday
            if (actual != null && actual <= now && due.any { snoozed || it >= actual }) {
                post(context, test = false, count = due.size)
            }
            if (due.isEmpty()) context.getSystemService(NotificationManager::class.java).cancel(notificationTag, 1)

            val nextDaily = active.mapNotNull { med ->
                val current = scheduledAt(med, today, zone) ?: return@mapNotNull null
                if (current in dailyDue && current > now) current
                else scheduledAt(med, today.plusDays(1), zone)
            }.minOrNull()
            val nextHrt = plans.mapNotNull { it.occurrences(now + 1, now + 366 * HRT_DAY_MS, zone).firstOrNull() }.minOrNull()
            val next = listOfNotNull(nextDaily, nextHrt).minOrNull()
            if (next == null) {
                context.getSystemService(AlarmManager::class.java).cancel(token(context, fire, 1))
            } else schedule(context, next, fire, 1)
        }

    private fun createChannel(context: Context): NotificationManager {
        val manager = context.getSystemService(NotificationManager::class.java)
        val previous = manager.getNotificationChannel("medication")
        val importance = if (previous?.importance == NotificationManager.IMPORTANCE_NONE) {
            NotificationManager.IMPORTANCE_NONE
        } else {
            NotificationManager.IMPORTANCE_HIGH
        }
        manager.createNotificationChannel(NotificationChannel(channel, I18n.translate(context, "enh_alarm_title"), importance).apply {
            description = I18n.translate(context, "reminder_channel_desc")
            setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
                AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT).build())
            enableVibration(true)
            lockscreenVisibility = Notification.VISIBILITY_PRIVATE
        })
        return manager
    }

    fun settingsIntent(context: Context): Intent {
        createChannel(context)
        return Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            .putExtra(Settings.EXTRA_CHANNEL_ID, channel)
    }

    fun canNotify(context: Context): Boolean {
        val manager = createChannel(context)
        return manager.areNotificationsEnabled() &&
            manager.getNotificationChannel(channel).importance > NotificationManager.IMPORTANCE_NONE &&
            (Build.VERSION.SDK_INT < 33 ||
                context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED)
    }

    fun sendTest(context: Context): Boolean = post(context, test = true, count = 0)

    private fun post(context: Context, test: Boolean, count: Int): Boolean {
        if (!canNotify(context)) return false
        val manager = context.getSystemService(NotificationManager::class.java)
        val page = Intent(context, MainActivity::class.java).setData(Uri.parse("journal://open/medication"))
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val open = PendingIntent.getActivity(context, 2, page, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val title = I18n.translate(context, if (test) "reminder_test" else "enh_alarm_title")
        val body = if (test) I18n.translate(context, "reminder_test_body")
            else I18n.translate(context, "reminder_pending_count", mapOf("count" to count.toString()))
        val notification = Notification.Builder(context, channel).setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title).setContentText(body)
            .setCategory(Notification.CATEGORY_REMINDER)
            .setVisibility(Notification.VISIBILITY_PRIVATE).setAutoCancel(true).setContentIntent(open)
            .addAction(Notification.Action.Builder(null, I18n.translate(context, "reminder_open"), open).build())
        if (!test) notification.addAction(Notification.Action.Builder(
            null, I18n.translate(context, "reminder_snooze"), token(context, snoozeAction, 5)
        ).build())
        manager.notify(notificationTag, if (test) 7 else 1, notification.build())
        return true
    }

    fun snoozeIfRequested(context: Context, intent: Intent): Boolean {
        if (intent.action != snoozeAction) return false
        schedule(context, System.currentTimeMillis() + 600_000, snoozeFire, 6)
        context.getSystemService(NotificationManager::class.java).cancel(notificationTag, 1)
        return true
    }

    fun isSnoozed(intent: Intent) = intent.action == snoozeFire
    fun alarmTime(intent: Intent): Long? = if (intent.action == fire || isSnoozed(intent)) {
        intent.getLongExtra(nextKey, 0).takeIf { it > 0 }
    } else null
}

class MedicationReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        val app = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                if (!Reminders.snoozeIfRequested(app, intent)) {
                    Reminders.refresh(app, MedicationRepository.open(app), Reminders.alarmTime(intent), Reminders.isSnoozed(intent))
                }
            } catch (exception: Exception) {
                android.util.Log.w("MedicationReminder", "Local reminder reconciliation failed: ${exception.javaClass.simpleName}")
            } finally {
                pending.finish()
            }
        }
    }
}
