package com.gamescheck.app.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import com.gamescheck.app.data.Store
import com.gamescheck.app.usage.TodaySync

class ChecklistWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val ctx = context.applicationContext
        runCatching {
            Store.init(ctx)
            TodaySync.sync(ctx)
        }
        WidgetRenderer.updateAll(ctx)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH) {
            val ctx = context.applicationContext
            runCatching {
                Store.init(ctx)
                TodaySync.sync(ctx)
            }
            WidgetRenderer.updateAll(ctx)
        }
    }

    companion object {
        const val ACTION_REFRESH = "com.gamescheck.app.ACTION_WIDGET_REFRESH"
    }
}
