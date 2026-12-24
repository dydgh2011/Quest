package io.github.dydgh2011.quest.data

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import io.github.dydgh2011.quest.appContainer
import io.github.dydgh2011.quest.domain.GameDay
import java.time.Duration
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

/**
 * Closes finished days shortly after 4 a.m. and refreshes the widget.
 * WorkManager may run it late (Doze, battery saver) or not at all while the phone is off;
 * that is fine because every read also closes missed days (see QuestGame.sync).
 */
class DayCloseWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        applicationContext.appContainer.repository.sync()
        return Result.success()
    }

    companion object {
        private const val WORK_NAME = "day-close"

        /** Idempotent: KEEP leaves an already-scheduled job alone, so calling on every app start is safe. */
        fun schedule(context: Context) {
            val now = LocalDateTime.now()
            // A couple of minutes after the boundary so the clock is safely past 04:00.
            val delay = Duration.between(now, GameDay.nextRollover(now).plusMinutes(2))
            val request = PeriodicWorkRequestBuilder<DayCloseWorker>(24, TimeUnit.HOURS)
                .setInitialDelay(delay.toMinutes(), TimeUnit.MINUTES)
                .build()
            WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
        }
    }
}
