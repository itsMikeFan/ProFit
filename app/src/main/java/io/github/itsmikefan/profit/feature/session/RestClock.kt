package io.github.itsmikefan.profit.feature.session

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import io.github.itsmikefan.profit.ProFitApplication
import io.github.itsmikefan.profit.R
import io.github.itsmikefan.profit.core.SetValues
import java.time.LocalDate
import kotlinx.coroutines.launch
import io.github.itsmikefan.profit.core.Workout
import io.github.itsmikefan.profit.reminders.Reminders

/**
 * The rest stopwatch, shared by the session screen and the ongoing workout notification so either can
 * start or stop it. One open workout at a time.
 */
object RestClock {
    // Default importance (sound and vibration off on the channel): many phones hide silent (low) notifications
    // on the lock screen, and the timer must show there. Channel importance can't change, hence a new id.
    private const val CHANNEL = "workout_live"
    private const val OLD_CHANNEL = "workout"
    // Separate loud channel: Huawei Health (and other watch apps) skip silent ongoing notifications.
    private const val DONE_CHANNEL = "rest_done"
    private const val DONE_ID = 4202
    const val NOTIFICATION_ID = 4201
    const val ACTION_START = "io.github.itsmikefan.profit.REST_START"
    const val ACTION_STOP = "io.github.itsmikefan.profit.REST_STOP"
    const val ACTION_DONE = "io.github.itsmikefan.profit.REST_DONE"
    const val ACTION_LOG = "io.github.itsmikefan.profit.LOG_SET"

    /** The set the notification's Log button saves, kept up to date by the session screen. */
    data class NextSet(
        val cardId: String,
        val exerciseId: String,
        val date: LocalDate,
        val label: String,
        val values: SetValues,
        val loading: String?,
        val guide: String?,
        val target: Int?,
    )
    private var next: NextSet? = null

    var startedAt by mutableStateOf<Long?>(null)
        private set
    /** Rest measured by the last stop, saved on the next set logged. */
    var pendingSeconds by mutableStateOf<Int?>(null)
        private set
    /** Rest guide of the card whose timer ran last, e.g. "2–3 min". */
    var guide by mutableStateOf<String?>(null)
        private set
    /** Seconds after which "Rest done" buzzes (the low end of the card's rest guide). */
    private var target: Int? = null

    private var sessionId: String? = null
    private var workoutStartedAt = 0L

    val isOpen get() = sessionId != null
    val openSessionId get() = sessionId

    /** Shows the notification for an unfinished workout. */
    fun open(context: Context, id: String, workoutStart: Long) {
        if (sessionId == id) return
        sessionId = id
        workoutStartedAt = workoutStart
        refresh(context)
    }

    fun updateNext(context: Context, n: NextSet?) {
        if (n == next) return
        next = n
        refresh(context)
    }

    /** Notification's Log button: saves [next] as shown, then starts rest like logging in the app. */
    suspend fun logNext(context: Context) {
        val n = next ?: return
        next = null // until the session screen works out the following set; stops a double tap logging twice
        val repo = (context.applicationContext as ProFitApplication).sessions
        repo.logSet(n.exerciseId, n.cardId, n.date, n.values.weightKg, n.values.reps, "normal", take(context), n.loading)
        start(context, n.guide, n.target)
    }

    /** Hides the notification and forgets the timer, if [id] is the open workout. */
    fun close(context: Context, id: String) {
        if (sessionId != id) return
        sessionId = null
        startedAt = null
        pendingSeconds = null
        next = null
        cancelDone(context)
        NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
    }

    fun start(context: Context, newGuide: String?, newTarget: Int? = null) {
        val now = System.currentTimeMillis()
        startedAt = now
        newGuide?.let { guide = it }
        newTarget?.let { target = it }
        pendingSeconds = null
        cancelDone(context)
        target?.takeIf { it > 0 }?.let { scheduleDone(context, now + it * 1000L) }
        refresh(context)
    }

    fun stop(context: Context) {
        val started = startedAt ?: return
        pendingSeconds = ((System.currentTimeMillis() - started) / 1000).toInt()
        startedAt = null
        cancelDone(context)
        refresh(context)
    }

    fun toggle(context: Context, newGuide: String?, newTarget: Int?) =
        if (startedAt == null) start(context, newGuide, newTarget) else stop(context)

    private fun scheduleDone(context: Context, at: Long) {
        val alarms = context.getSystemService(AlarmManager::class.java)
        val pending = action(context, ACTION_DONE)
        // shortcut: without the exact-alarm permission Android may fire this late while the phone dozes.
        if (Reminders.canExact(context)) alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
        else alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
    }

    private fun cancelDone(context: Context) {
        context.getSystemService(AlarmManager::class.java).cancel(action(context, ACTION_DONE))
        NotificationManagerCompat.from(context).cancel(DONE_ID)
    }

    /** The alarm fired: buzz the phone (and a paired watch) once while the stopwatch keeps running. */
    fun notifyDone(context: Context) {
        if (startedAt == null || !Reminders.canPost(context)) return
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(DONE_CHANNEL, context.getString(R.string.rest_done_channel), NotificationManager.IMPORTANCE_HIGH)
        )
        val open = context.packageManager.getLaunchIntentForPackage(context.packageName)
        val n = NotificationCompat.Builder(context, DONE_CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.rest_done))
            .setContentText(guide?.let { context.getString(R.string.rest_target, it) })
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setAutoCancel(true)
            .setTimeoutAfter(2 * 60_000L)
            .setContentIntent(open?.let { PendingIntent.getActivity(context, 0, it, PendingIntent.FLAG_IMMUTABLE) })
            .build()
        try {
            NotificationManagerCompat.from(context).notify(DONE_ID, n)
        } catch (e: SecurityException) {
            // Permission revoked between the check and the post; nothing to show.
        }
    }

    /** Rest to store on the set being logged; a running stopwatch is stopped and its time used. */
    fun take(context: Context): Int? {
        stop(context)
        return pendingSeconds.also { pendingSeconds = null }
    }

    fun refresh(context: Context) {
        if (!isOpen || !Reminders.canPost(context)) return
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.deleteNotificationChannel(OLD_CHANNEL)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, context.getString(R.string.workout_channel), NotificationManager.IMPORTANCE_DEFAULT).apply {
                setSound(null, null)
                enableVibration(false)
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            }
        )
        // Opens the set screen over the lock screen; when unlocked it hands over to the full app.
        val open = Intent(context, LockSetActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val resting = startedAt
        val b = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setOngoing(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(PendingIntent.getActivity(context, 0, open, PendingIntent.FLAG_IMMUTABLE))
            .setShowWhen(true)
            .setUsesChronometer(true)
        val detail = if (resting != null) {
            b.setWhen(resting)
                .setContentTitle(context.getString(R.string.resting))
                .addAction(0, context.getString(R.string.stop), action(context, ACTION_STOP))
            guide?.let { context.getString(R.string.rest_target, it) }
        } else {
            b.setWhen(workoutStartedAt)
                .setContentTitle(context.getString(R.string.workout_in_progress))
                .addAction(0, context.getString(R.string.start_rest), action(context, ACTION_START))
            pendingSeconds?.let { context.getString(R.string.rest_saved_next, Workout.formatSeconds(it.toLong())) }
        }
        val n = next
        if (n == null) b.setContentText(detail)
        else {
            // The next set gets the main line; rest target or saved rest moves to the header.
            b.setContentText(n.label).setSubText(detail)
                .addAction(0, context.getString(R.string.log_short), action(context, ACTION_LOG))
        }
        try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, b.build())
        } catch (e: SecurityException) {
            // Permission revoked between the check and the post; nothing to show.
        }
    }

    private fun action(context: Context, name: String) = PendingIntent.getBroadcast(
        context, name.hashCode(), Intent(context, RestActionReceiver::class.java).setAction(name), PendingIntent.FLAG_IMMUTABLE,
    )
}

/** Start/Stop buttons on the workout notification. */
class RestActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        // The app was closed since the notification was posted: there's no workout to time, so clear it.
        if (!RestClock.isOpen) {
            NotificationManagerCompat.from(context).cancel(RestClock.NOTIFICATION_ID)
            return
        }
        when (intent.action) {
            RestClock.ACTION_STOP -> RestClock.stop(context)
            RestClock.ACTION_START -> RestClock.start(context, null)
            RestClock.ACTION_DONE -> RestClock.notifyDone(context)
            RestClock.ACTION_LOG -> {
                val result = goAsync()
                (context.applicationContext as ProFitApplication).appScope.launch {
                    try { RestClock.logNext(context) } finally { result.finish() }
                }
            }
        }
    }
}
