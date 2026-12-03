package io.github.itsmikefan.profit.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import io.github.itsmikefan.profit.ProFitApplication
import kotlinx.coroutines.launch

/** Fires reminders, and re-registers all alarms after a reboot, app update, clock or time-zone change. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as ProFitApplication
        val result = goAsync()
        app.appScope.launch {
            try {
                if (intent.action == ACTION_FIRE) {
                    intent.getStringExtra(Reminders.EXTRA_ID)?.let { Reminders.fire(context, it) }
                } else {
                    Reminders.scheduleAll(context)
                }
            } finally {
                result.finish()
            }
        }
    }

    companion object {
        const val ACTION_FIRE = "io.github.itsmikefan.profit.REMINDER"
    }
}
