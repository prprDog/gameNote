package com.gamescheck.app.notify

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.gamescheck.app.data.Settings
import com.gamescheck.app.data.Store
import com.gamescheck.app.util.DateUtils
import java.time.LocalDateTime
import java.time.LocalTime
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
        val settings = Store.snapshot().settings
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = pendingIntent(ctx)
        am.cancel(pi)
        if (!settings.notifyEnabled) return

        val next = nextSlot(settings, LocalDateTime.now()) ?: return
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

    /** 窗口内下一个提醒时刻；窗口外返回明天窗口起点 */
    fun nextSlot(settings: Settings, now: LocalDateTime): LocalDateTime? {
        val start = DateUtils.parseTime(settings.windowStart) ?: return null
        val end = DateUtils.parseTime(settings.windowEnd) ?: return null
        if (!end.isAfter(start)) return null
        val step = settings.intervalMinutes.coerceIn(5, 240).toLong()
        for (dayOffset in 0..1) {
            val day = now.toLocalDate().plusDays(dayOffset.toLong())
            val endAt = day.atTime(end)
            var slot = day.atTime(start)
            while (slot.isBefore(endAt)) {
                if (slot.isAfter(now)) return slot
                slot = slot.plusMinutes(step)
            }
        }
        return null
    }

    fun insideWindow(settings: Settings, t: LocalTime): Boolean {
        val start = DateUtils.parseTime(settings.windowStart) ?: return false
        val end = DateUtils.parseTime(settings.windowEnd) ?: return false
        return !t.isBefore(start) && t.isBefore(end)
    }
}
