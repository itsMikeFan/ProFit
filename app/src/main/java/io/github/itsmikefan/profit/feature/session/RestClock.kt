package io.github.itsmikefan.profit.feature.session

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
import io.github.itsmikefan.profit.R
import io.github.itsmikefan.profit.core.Workout
import io.github.itsmikefan.profit.reminders.Reminders

/**
 * The rest stopwatch, shared by the session screen and the ongoing workout notification so either can
 * start or stop it. One open workout at a time.
 */
object RestClock {
    private const val CHANNEL = "workout"
    const val NOTIFICATION_ID = 4201
    const val ACTION_START = "io.github.itsmikefan.profit.REST_START"
    const val ACTION_STOP = "io.github.itsmikefan.profit.REST_STOP"

    var startedAt by mutableStateOf<Long?>(null)
        private set
    /** Rest measured by the last stop, saved on the next set logged. */
    var pendingSeconds by mutableStateOf<Int?>(null)
        private set
    /** Rest guide of the card whose timer ran last, e.g. "2–3 min". */
    var guide by mutableStateOf<String?>(null)
        private set

    private var sessionId: String? = null
    private var workoutStartedAt = 0L

    val isOpen get() = sessionId != null

    /** Shows the notification for an unfinished workout. */
    fun open(context: Context, id: String, workoutStart: Long) {
        if (sessionId == id) return
        sessionId = id
        workoutStartedAt = workoutStart
        refresh(context)
    }

    /** Hides the notification and forgets the timer, if [id] is the open workout. */
    fun close(context: Context, id: String) {
        if (sessionId != id) return
        sessionId = null
        startedAt = null
        pendingSeconds = null
        NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
    }

    fun start(context: Context, newGuide: String?) {
        startedAt = System.currentTimeMillis()
        newGuide?.let { guide = it }
        pendingSeconds = null
        refresh(context)
    }

    fun stop(context: Context) {
        val started = startedAt ?: return
        pendingSeconds = ((System.currentTimeMillis() - started) / 1000).toInt()
        startedAt = null
        refresh(context)
    }

    fun toggle(context: Context, newGuide: String?) = if (startedAt == null) start(context, newGuide) else stop(context)

    /** Rest to store on the set being logged; a running stopwatch is stopped and its time used. */
    fun take(context: Context): Int? {
        stop(context)
        return pendingSeconds.also { pendingSeconds = null }
    }

    fun refresh(context: Context) {
        if (!isOpen || !Reminders.canPost(context)) return
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, context.getString(R.string.workout_channel), NotificationManager.IMPORTANCE_LOW)
        )
        // Same intent as the launcher icon: brings the running workout back instead of restarting the app.
        val open = context.packageManager.getLaunchIntentForPackage(context.packageName)
        val resting = startedAt
        val b = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setOngoing(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(open?.let { PendingIntent.getActivity(context, 0, it, PendingIntent.FLAG_IMMUTABLE) })
            .setShowWhen(true)
            .setUsesChronometer(true)
        if (resting != null) {
            b.setWhen(resting)
                .setContentTitle(context.getString(R.string.resting))
                .setContentText(guide?.let { context.getString(R.string.rest_target, it) })
                .addAction(0, context.getString(R.string.stop), action(context, ACTION_STOP))
        } else {
            b.setWhen(workoutStartedAt)
                .setContentTitle(context.getString(R.string.workout_in_progress))
                .setContentText(pendingSeconds?.let { context.getString(R.string.rest_saved_next, Workout.formatSeconds(it.toLong())) })
                .addAction(0, context.getString(R.string.start_rest), action(context, ACTION_START))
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
        }
    }
}
