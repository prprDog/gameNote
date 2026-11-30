package com.gamescheck.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.gamescheck.app.R
import com.gamescheck.app.data.AppScanner
import com.gamescheck.app.data.AppState
import com.gamescheck.app.data.Store
import com.gamescheck.app.ui.MainActivity
import com.gamescheck.app.util.AppIcons
import com.gamescheck.app.util.DateUtils

object WidgetRenderer {

    fun updateAll(ctx: Context) {
        val mgr = AppWidgetManager.getInstance(ctx) ?: return
        val ids = mgr.getAppWidgetIds(ComponentName(ctx, ChecklistWidgetProvider::class.java))
        if (ids == null || ids.isEmpty()) return
        val state = Store.snapshot()
        ids.forEach { id -> runCatching { render(ctx, mgr, id, state) } }
    }

    private fun render(ctx: Context, mgr: AppWidgetManager, id: Int, state: AppState) {
        val today = DateUtils.todayKey()
        val apps = state.orderedForDisplay()
        val done = state.doneCount(today)
        val target = state.targetCount(today)
        val pending = state.pending(today)

        val hDp = try {
            val opts = mgr.getAppWidgetOptions(id)
            val maxH = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0)
            val minH = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 110)
            if (maxH in 60..800) maxH else minH
        } catch (t: Throwable) {
            110
        }
        val maxRows = ((hDp - 58) / 25).coerceIn(1, 7)

        val rv = RemoteViews(ctx.packageName, R.layout.widget_main)
        rv.setTextViewText(R.id.widget_title, ctx.getString(R.string.app_name))
        rv.setTextViewText(R.id.widget_progress_text, "$done/$target")
        val pct = if (target > 0) done * 100 / target else 0
        rv.setProgressBar(R.id.widget_progress, 100, pct, false)
        rv.removeAllViews(R.id.widget_rows)

        when {
            apps.isEmpty() -> rv.setTextViewText(R.id.widget_hint, "还没有游戏，点此添加")
            pending.isEmpty() -> rv.setTextViewText(R.id.widget_hint, "今日全部完成")
            else -> {
                pending.take(maxRows).forEach { app ->
                    val row = RemoteViews(ctx.packageName, R.layout.widget_row)
                    val icon = if (app.custom) AppIcons.letterBitmap(app.label, 64)
                    else AppIcons.bitmap(ctx, app.pkg, 64)
                    if (icon != null) {
                        row.setImageViewBitmap(R.id.row_icon, icon)
                    } else {
                        row.setImageViewResource(R.id.row_icon, R.drawable.ic_launcher_foreground)
                    }
                    row.setTextViewText(R.id.row_label, app.label)
                    val minutes = state.statOf(today, app.pkg).minutes
                    row.setTextViewText(R.id.row_state, if (minutes > 0) "${minutes}′" else "")
                    val li = AppScanner.launchIntent(ctx, app.pkg)
                    if (li != null) {
                        li.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        val pi = PendingIntent.getActivity(
                            ctx, app.pkg.hashCode(), li,
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        )
                        row.setOnClickPendingIntent(R.id.row_root, pi)
                    }
                    rv.addView(R.id.widget_rows, row)
                }
                val rest = pending.size - maxRows
                rv.setTextViewText(R.id.widget_hint, if (rest > 0) "还有 $rest 款没完成" else "")
            }
        }

        val open = Intent(ctx, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val openPi = PendingIntent.getActivity(
            ctx, 99, open,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        rv.setOnClickPendingIntent(R.id.widget_root, openPi)

        mgr.updateAppWidget(id, rv)
    }
}
