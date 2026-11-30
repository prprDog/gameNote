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
                if (!s.hasReminderPending(today)) {
                    // 今天需要提醒的都完成了：收起通知
                    Notifier.cancel(ctx)
                } else {
                    val pending = s.pendingNow(today, LocalTime.now())
                    if (pending.isNotEmpty() && Notifier.showPending(ctx, pending)) {
                        Store.update { st -> st.markNotified(today, pending.map { it.pkg }) }
                    }
                }
            }
            WidgetRenderer.updateAll(ctx)
            ReminderScheduler.schedule(ctx)
        }
    }
}
