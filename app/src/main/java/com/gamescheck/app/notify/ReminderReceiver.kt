package com.gamescheck.app.notify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.gamescheck.app.data.Store
import com.gamescheck.app.usage.TodaySync
import com.gamescheck.app.util.DateUtils
import com.gamescheck.app.widget.WidgetRenderer
import java.time.LocalTime

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val ctx = context.applicationContext
        runCatching {
            Store.init(ctx)
            TodaySync.sync(ctx)
            val s = Store.snapshot()
            val today = DateUtils.todayKey()
            if (s.settings.notifyEnabled) {
                val pending = s.pending(today)
                if (pending.isNotEmpty() && ReminderScheduler.insideWindow(s.settings, LocalTime.now())) {
                    Notifier.showPending(ctx, pending)
                } else if (pending.isEmpty()) {
                    Notifier.cancel(ctx)
                }
            }
            WidgetRenderer.updateAll(ctx)
            ReminderScheduler.schedule(ctx)
        }
    }
}
