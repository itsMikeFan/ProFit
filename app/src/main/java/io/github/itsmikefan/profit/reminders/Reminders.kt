package io.github.itsmikefan.profit.reminders

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import io.github.itsmikefan.profit.MainActivity
import io.github.itsmikefan.profit.ProFitApplication
import io.github.itsmikefan.profit.R
import io.github.itsmikefan.profit.core.Program
import io.github.itsmikefan.profit.core.ReminderTime
import io.github.itsmikefan.profit.data.Reminder
import kotlinx.coroutines.flow.first
import java.time.LocalDateTime
import java.time.ZoneId

/** Schedules one alarm per enabled reminder; each reminder has its own notification channel. */
object Reminders {
    const val EXTRA_ID = "reminder_id"
    const val EXTRA_OPEN = "open"

    private val everyDay = (1..7).toList()

    /** Stable ids, so merging a backup into a fresh install doesn't duplicate them. */
    fun defaults() = listOf(
        Reminder(id = "reminder-workout", type = "workout", title = "Workout", text = "", minuteOfDay = 17 * 60, daysOfWeek = listOf(1, 2, 4, 5), enabled = true),
        Reminder(id = "reminder-creatine", type = "creatine", title = "Creatine", text = "Creatine 5 g", minuteOfDay = 8 * 60, daysOfWeek = everyDay, enabled = false),
        Reminder(id = "reminder-weight", type = "weight", title = "Log weight", text = "Weigh in before breakfast", minuteOfDay = 8 * 60, daysOfWeek = everyDay, enabled = true),
        Reminder(id = "reminder-food", type = "food", title = "Log food", text = "Under half your calories are logged today", minuteOfDay = 21 * 60, daysOfWeek = everyDay, enabled = false),
        Reminder(id = "reminder-checkin", type = "checkin", title = "Weekly check-in", text = "See how your weight moved this week", minuteOfDay = 9 * 60, daysOfWeek = listOf(1), enabled = true),
    )

    fun canPost(context: Context) = Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun canExact(context: Context) =
        Build.VERSION.SDK_INT < 31 || context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

    suspend fun scheduleAll(context: Context) {
        val db = (context.applicationContext as ProFitApplication).db
        db.body().allReminders().forEach { schedule(context, it) }
    }

    /** Sets (or cancels) the next alarm for [r]. */
    fun schedule(context: Context, r: Reminder) {
        val alarms = context.getSystemService(AlarmManager::class.java)
        val pending = alarmIntent(context, r.id)
        alarms.cancel(pending)
        if (!r.enabled) return
        val next = ReminderTime.next(r.minuteOfDay, r.daysOfWeek, LocalDateTime.now()) ?: return
        val at = next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        if (canExact(context)) {
            alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
        } else {
            alarms.setWindow(AlarmManager.RTC_WAKEUP, at, 10 * 60_000L, pending)
        }
    }

    fun cancel(context: Context, r: Reminder) {
        context.getSystemService(AlarmManager::class.java).cancel(alarmIntent(context, r.id))
        context.getSystemService(NotificationManager::class.java).deleteNotificationChannel(channelId(r))
    }

    /** Called when an alarm fires: posts the notification unless its condition says to skip, then reschedules. */
    suspend fun fire(context: Context, id: String) {
        val app = context.applicationContext as ProFitApplication
        val db = app.db
        val r = db.body().reminder(id) ?: return
        val today = Program.gymDate(LocalDateTime.now())
        val text: String? = when (r.type) {
            "workout" -> {
                val plan = db.training().activePlan().first()
                val day = plan?.let { p -> db.training().days(p.id).first().firstOrNull { it.day.weekday == today.dayOfWeek.value } }
                val done = db.sessions().latestOn(today)?.finishedAt != null
                if (day == null || done) null else r.text.ifBlank { context.getString(R.string.day_today, day.day.name) }
            }
            "weight" -> if (db.body().weightOn(today) != null) null else r.text
            "food" -> {
                val target = db.food().targetOn(today).first()?.kcal ?: 0.0
                val eaten = db.food().log(today).first().sumOf { it.kcal }
                if (target > 0 && eaten >= target / 2) null else r.text
            }
            else -> r.text
        }
        if (text != null && r.enabled) notify(context, r, text)
        schedule(context, r)
    }

    private fun notify(context: Context, r: Reminder, text: String) {
        if (!canPost(context)) return
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(channelId(r), r.title, NotificationManager.IMPORTANCE_DEFAULT))
        val open = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            .putExtra(EXTRA_OPEN, if (r.type == "checkin") "progress" else if (r.type == "food") "eat" else "today")
        val tap = PendingIntent.getActivity(context, r.id.hashCode(), open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val n = NotificationCompat.Builder(context, channelId(r))
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(r.title)
            .setContentText(text)
            .setContentIntent(tap)
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(r.id.hashCode(), n)
        } catch (e: SecurityException) {
            // Permission revoked between the check and the post; nothing to show.
        }
    }

    private fun channelId(r: Reminder) = "reminder_${r.id}"

    private fun alarmIntent(context: Context, id: String): PendingIntent = PendingIntent.getBroadcast(
        context,
        id.hashCode(),
        Intent(context, ReminderReceiver::class.java).setAction(ReminderReceiver.ACTION_FIRE).putExtra(EXTRA_ID, id),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
}
