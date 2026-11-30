package com.gamescheck.app.notify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.gamescheck.app.data.Store
import com.gamescheck.app.usage.TodaySync
import com.gamescheck.app.widget.WidgetRenderer

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val ctx = context.applicationContext
        runCatching {
            Store.init(ctx)
            Work.ensure(ctx)
            TodaySync.sync(ctx)
            WidgetRenderer.updateAll(ctx)
            ReminderScheduler.schedule(ctx)
        }
    }
}
