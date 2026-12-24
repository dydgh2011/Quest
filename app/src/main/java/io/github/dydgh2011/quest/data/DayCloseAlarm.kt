package io.github.dydgh2011.quest.data

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import io.github.dydgh2011.quest.appContainer
import io.github.dydgh2011.quest.domain.GameDay
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Closes the day and redraws the widget right after 4 a.m.
 *
 * Why an alarm and not only WorkManager: periodic work drifts (on the A34 it had slid to ~7 a.m.)
 * and Doze postpones jobs for hours at night, so the widget kept showing yesterday in the morning.
 * AllowWhileIdle alarms still fire during Doze; exact timing is used when the user has allowed it.
 * The alarm is one-shot: each run schedules the next one. DayCloseWorker stays as a backup.
 */
object DayCloseAlarm {
    private const val REQUEST_CODE = 4

    fun schedule(context: Context) {
        val now = LocalDateTime.now()
        val at = GameDay.nextRollover(now).plusMinutes(1)
        val millis = at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val alarms = context.getSystemService(AlarmManager::class.java)
        // Exact needs the "Alarms & reminders" permission (off by default on Android 14+).
        // Without it the inexact alarm may be delivered up to ~1 hour late — still well before
        // the old ~7 a.m. WorkManager run.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarms.canScheduleExactAlarms()) {
            alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pendingIntent(context))
        } else {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pendingIntent(context))
        }
    }

    private fun pendingIntent(context: Context): PendingIntent = PendingIntent.getBroadcast(
        context,
        REQUEST_CODE,
        Intent(context, DayCloseAlarmReceiver::class.java),
        // Same request code + intent every time, so a new schedule replaces the old one.
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
}

/**
 * Runs for the 4 a.m. alarm and for system events that clear or shift alarms (reboot, app update,
 * clock or time-zone change): close finished days — which also redraws the widgets — then book
 * the next alarm. Exported only so the system can deliver those events; running it early is harmless.
 */
class DayCloseAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        // goAsync: keep the process alive while the database work runs (receivers are short-lived).
        val pending = goAsync()
        alarmScope.launch {
            try {
                context.appContainer.repository.sync()
            } finally {
                DayCloseAlarm.schedule(context)
                pending.finish()
            }
        }
    }
}

private val alarmScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
