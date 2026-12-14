package io.github.mhdzli.jooje.reminders

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import io.github.mhdzli.jooje.MainActivity
import io.github.mhdzli.jooje.R
import io.github.mhdzli.jooje.data.JoojeDatabase
import io.github.mhdzli.jooje.data.Prefs
import io.github.mhdzli.jooje.domain.ReminderPlanner
import io.github.mhdzli.jooje.ui.format.Fmt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * One inexact alarm per baby at "last feed + interval". setAndAllowWhileIdle
 * may fire a few minutes late in Doze, which is fine for a feeding reminder and
 * needs no exact-alarm permission.
 */
object Reminders {
    private const val CHANNEL = "feeding"
    private const val EXTRA_BABY = "baby_id"

    /** Recomputes every baby's alarm. Call after any feed changes, on boot and on settings changes. */
    suspend fun rescheduleAll(context: Context) {
        val app = context.applicationContext
        val db = JoojeDatabase.get(app)
        val prefs = Prefs(app)
        val alarms = app.getSystemService(AlarmManager::class.java)
        val now = System.currentTimeMillis()
        for (baby in db.babyDao().getAll()) {
            val pending = pendingIntent(app, baby.id)
            alarms.cancel(pending)
            if (!prefs.remindersEnabled) continue
            val last = db.eventDao().lastFeed(baby.id)?.startTime
            val at = ReminderPlanner.nextReminder(last, prefs.reminderIntervalMinutes, now) ?: continue
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
        }
    }

    fun cancel(context: Context, babyId: Long) {
        context.getSystemService(AlarmManager::class.java).cancel(pendingIntent(context, babyId))
        NotificationManagerCompat.from(context).cancel(babyId.toInt())
    }

    private fun pendingIntent(context: Context, babyId: Long): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            babyId.toInt(),
            Intent(context, ReminderReceiver::class.java).putExtra(EXTRA_BABY, babyId),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    internal suspend fun notifyIfDue(context: Context, babyId: Long) {
        val prefs = Prefs(context)
        if (!prefs.remindersEnabled) return
        val db = JoojeDatabase.get(context)
        val baby = db.babyDao().getAll().firstOrNull { it.id == babyId } ?: return
        val last = db.eventDao().lastFeed(babyId) ?: return
        // A feed may have been logged after the alarm was set; only remind if still due.
        val dueAt = last.startTime + prefs.reminderIntervalMinutes * 60_000L
        if (System.currentTimeMillis() < dueAt - 60_000L) return
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return

        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, context.getString(R.string.reminder_channel), NotificationManager.IMPORTANCE_DEFAULT),
        )
        val open = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.reminder_title, baby.name))
            .setContentText(
                context.getString(
                    R.string.reminder_text,
                    Fmt.time(context, last.startTime),
                    Fmt.duration(context.resources, System.currentTimeMillis() - last.startTime),
                ),
            )
            .setContentIntent(open)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .build()
        NotificationManagerCompat.from(context).notify(babyId.toInt(), notification)
    }

    internal fun babyIdOf(intent: Intent): Long = intent.getLongExtra(EXTRA_BABY, -1)
}

private val receiverScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

/** Runs [block] off the main thread while keeping the receiver alive. */
private fun BroadcastReceiver.async(block: suspend () -> Unit) {
    val pending = goAsync()
    receiverScope.launch {
        try {
            block()
        } finally {
            pending.finish()
        }
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        async { Reminders.notifyIfDue(app, Reminders.babyIdOf(intent)) }
    }
}

/** Alarms are lost on reboot (and on app update); set them again. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED && intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val app = context.applicationContext
        async { Reminders.rescheduleAll(app) }
    }
}
