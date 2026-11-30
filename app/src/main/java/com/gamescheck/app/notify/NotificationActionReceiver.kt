package com.gamescheck.app.notify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.gamescheck.app.data.Store
import com.gamescheck.app.data.Tasks
import com.gamescheck.app.usage.TodaySync
import com.gamescheck.app.util.DateUtils
import com.gamescheck.app.widget.WidgetRenderer

class NotificationActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val ctx = context.applicationContext
        val pkg = intent.getStringExtra("pkg")
        runCatching {
            Store.init(ctx)
            when (intent.action) {
                Notifier.ACTION_SKIP -> {
                    if (pkg != null) Tasks.toggleSkip(ctx, pkg)
                    TodaySync.sync(ctx)
                    val s = Store.snapshot()
                    val today = DateUtils.todayKey()
                    val remaining = s.pendingInWindow(today, java.time.LocalTime.now())
                    if (remaining.isEmpty()) {
                        Notifier.cancel(ctx)
                    } else if (Notifier.showPending(ctx, remaining)) {
                        Store.update { st -> st.markNotified(today, remaining.map { it.pkg }) }
                    }
                }

                Notifier.ACTION_OPEN -> {
                    if (pkg != null) Tasks.launch(ctx, pkg)
                }

                else -> Unit
            }
            WidgetRenderer.updateAll(ctx)
            ReminderScheduler.schedule(ctx)
        }
    }
}
