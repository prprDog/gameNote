package com.gamescheck.app.usage

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Build
import android.os.Process
import java.time.LocalDate
import java.time.ZoneId

object UsageReader {

    private const val EV_START = 1 // ACTIVITY_RESUMED / MOVE_TO_FOREGROUND
    private const val EV_STOP = 2 // ACTIVITY_PAUSED / MOVE_TO_BACKGROUND

    fun hasAccess(ctx: Context): Boolean {
        return try {
            val appOps = ctx.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
            val mode: Int = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                appOps.unsafeCheckOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS,
                    Process.myUid(),
                    ctx.packageName
                )
            } else {
                @Suppress("DEPRECATION")
                appOps.checkOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS,
                    Process.myUid(),
                    ctx.packageName
                )
            }
            mode == AppOpsManager.MODE_ALLOWED
        } catch (e: Throwable) {
            false
        }
    }

    fun startOfTodayMs(): Long =
        LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

    /** 今日各包的前台时长（毫秒） */
    fun todayForegroundMs(ctx: Context): Map<String, Long> =
        foregroundMs(ctx, startOfTodayMs(), System.currentTimeMillis())

    fun foregroundMs(ctx: Context, from: Long, to: Long): Map<String, Long> {
        if (to <= from) return emptyMap()
        val usm = ctx.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            ?: return emptyMap()
        val result = HashMap<String, Long>()
        try {
            val events = usm.queryEvents(from, to) ?: return emptyMap()
            val event = UsageEvents.Event()
            val opened = HashMap<String, Long>()
            var any = false
            while (events.hasNextEvent()) {
                if (!events.getNextEvent(event)) break
                any = true
                val pkg = event.packageName ?: continue
                when (event.eventType) {
                    EV_START -> opened[pkg] = event.timeStamp
                    EV_STOP -> {
                        val started = opened.remove(pkg)
                        if (started != null && event.timeStamp > started) {
                            result[pkg] = (result[pkg] ?: 0L) + (event.timeStamp - started)
                        }
                    }
                }
            }
            // 仍在后台栈顶（未收到 stop）的会话
            val now = System.currentTimeMillis().coerceAtMost(to)
            opened.forEach { (pkg, started) ->
                if (now > started) result[pkg] = (result[pkg] ?: 0L) + (now - started)
            }
            if (!any) {
                fallbackStats(ctx, usm, from, to, result)
            }
        } catch (t: Throwable) {
            fallbackStats(ctx, usm, from, to, result)
        }
        return result
    }

    private fun fallbackStats(
        ctx: Context,
        usm: UsageStatsManager,
        from: Long,
        to: Long,
        out: MutableMap<String, Long>
    ) {
        runCatching {
            @Suppress("DEPRECATION")
            val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, from, to) ?: return
            stats.forEach { s ->
                val pkg = s.packageName ?: return@forEach
                if (s.totalTimeInForeground > (out[pkg] ?: 0L)) out[pkg] = s.totalTimeInForeground
            }
        }
    }
}
