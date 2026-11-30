package com.gamescheck.app.notify

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.gamescheck.app.data.Store
import com.gamescheck.app.usage.TodaySync
import com.gamescheck.app.util.DateUtils
import com.gamescheck.app.widget.WidgetRenderer
import java.util.concurrent.TimeUnit

class RefreshWorker(appContext: Context, params: WorkerParameters) :
    CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return try {
            Store.init(applicationContext)
            TodaySync.sync(applicationContext)
            WidgetRenderer.updateAll(applicationContext)
            val s = Store.snapshot()
            if (s.settings.notifyEnabled) {
                val pending = s.pending(DateUtils.todayKey())
                if (pending.isEmpty()) {
                    Notifier.cancel(applicationContext)
                } else if (ReminderScheduler.insideWindow(s.settings, java.time.LocalTime.now())) {
                    val slot = DateUtils.todayKey() + "@" + java.time.LocalTime.now().hour + ":" + (java.time.LocalTime.now().minute / 30)
                    if (slot != s.settings.lastNotifiedSlot) {
                        Notifier.showPending(applicationContext, pending)
                        Store.update { it.settings.lastNotifiedSlot = slot }
                    }
                }
            }
            ReminderScheduler.schedule(applicationContext)
            Result.success()
        } catch (t: Throwable) {
            Result.retry()
        }
    }
}

object Work {
    private const val NAME = "gamescheck-refresh"

    fun ensure(ctx: Context) {
        val request = PeriodicWorkRequestBuilder<RefreshWorker>(15, TimeUnit.MINUTES)
            .setInitialDelay(1, TimeUnit.MINUTES)
            .build()
        runCatching {
            WorkManager.getInstance(ctx)
                .enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.KEEP, request)
        }
    }
}
