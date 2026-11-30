package com.gamescheck.app.notify

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.gamescheck.app.data.AppState
import com.gamescheck.app.data.Store
import com.gamescheck.app.util.DateUtils
import java.time.LocalDateTime
import java.time.ZoneId

object ReminderScheduler {
    const val ACTION_REMINDER = "com.gamescheck.app.ACTION_REMINDER"
    private const val REQ = 9001

    private fun pendingIntent(ctx: Context): PendingIntent {
        val i = Intent(ctx, ReminderReceiver::class.java).setAction(ACTION_REMINDER)
        return PendingIntent.getBroadcast(
            ctx, REQ, i,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun schedule(ctx: Context) {
        val state = Store.snapshot()
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = pendingIntent(ctx)
        am.cancel(pi)
        if (!state.settings.notifyEnabled) return

        val next = nextSlot(state, LocalDateTime.now()) ?: return
        val at = next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val exact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()
        try {
            if (exact) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            }
        } catch (t: Throwable) {
            Log.w("GamesCheck", "schedule failed: ${t.message}")
            runCatching { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi) }
        }
    }

    fun cancel(ctx: Context) {
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        am.cancel(pendingIntent(ctx))
    }

    /**
     * 所有游戏时间段的并集里最早的下一个提醒时刻。
     * 每段按 start + k*间隔 生成槽位（含 start 本身，区间半开）。
     */
    fun nextSlot(state: AppState, now: LocalDateTime): LocalDateTime? {
        val windows = state.reminderWindows()
        if (windows.isEmpty()) return null
        val step = state.settings.intervalMinutes.coerceIn(5, 240).toLong()

        for (dayOffset in 0..1) {
            val day = now.toLocalDate().plusDays(dayOffset.toLong())
            var best: LocalDateTime? = null
            windows.forEach { w ->
                val start = DateUtils.parseTime(w.start) ?: return@forEach
                val end = DateUtils.parseTime(w.end) ?: return@forEach
                if (!end.isAfter(start)) return@forEach
                val endAt = day.atTime(end)
                var slot = day.atTime(start)
                while (slot.isBefore(endAt)) {
                    val bestNow = best
                    if (slot.isAfter(now) && (bestNow == null || slot.isBefore(bestNow))) {
                        best = slot
                    }
                    slot = slot.plusMinutes(step)
                }
            }
            if (best != null) return best
        }
        return null
    }
}
