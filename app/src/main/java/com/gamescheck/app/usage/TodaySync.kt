package com.gamescheck.app.usage

import android.content.Context
import com.gamescheck.app.data.Store
import com.gamescheck.app.util.DateUtils

object TodaySync {
    /** 读取今日前台时长并写入当天的 DayRecord，返回本次是否成功读到数据 */
    fun sync(ctx: Context): Boolean {
        val today = DateUtils.todayKey()
        val ok = UsageReader.hasAccess(ctx)
        val usage = if (ok) runCatching { UsageReader.todayForegroundMs(ctx) }.getOrElse { emptyMap() } else emptyMap()
        Store.update { s ->
            val rec = s.dayOf(today)
            s.apps.forEach { app ->
                val st = rec.stats.getOrPut(app.pkg) { com.gamescheck.app.data.DayStat() }
                if (ok) st.minutes = ((usage[app.pkg] ?: 0L) / 60_000L).toInt()
            }
        }
        return ok
    }
}
