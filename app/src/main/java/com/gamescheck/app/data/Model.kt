package com.gamescheck.app.data

import com.gamescheck.app.util.DateUtils
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalTime

const val DEFAULT_GROUP = "每日必登"

/** 提醒方式：跟随全局默认窗口 */
const val REMINDER_FOLLOW = 0

/** 提醒方式：自定义时间段 */
const val REMINDER_CUSTOM = 1

/** 提醒方式：关闭提醒（仍计入完成统计） */
const val REMINDER_OFF = 2

/** 每款游戏最多可设置的时间段数量 */
const val MAX_REMINDER_WINDOWS = 3

/** 同一款游戏两次提醒之间的最小间隔 */
const val NOTIFY_GAP_MS = 60L * 60L * 1000L

/** 一段提醒时间，半开区间 [start, end)，不支持跨午夜 */
data class TimeWindow(val start: String, val end: String) {
    val startTime: LocalTime? get() = DateUtils.parseTime(start)
    val endTime: LocalTime? get() = DateUtils.parseTime(end)

    fun isValid(): Boolean {
        val s = startTime ?: return false
        val e = endTime ?: return false
        return e.isAfter(s)
    }

    fun contains(t: LocalTime): Boolean {
        val s = startTime ?: return false
        val e = endTime ?: return false
        return !t.isBefore(s) && t.isBefore(e)
    }

    fun label(): String = "$start–$end"

    fun toJson(): JSONObject = JSONObject().apply {
        put("s", start)
        put("e", end)
    }

    companion object {
        fun fromJson(o: JSONObject): TimeWindow =
            TimeWindow(o.optString("s", ""), o.optString("e", ""))
    }
}

data class TrackedApp(
    val pkg: String,
    var label: String,
    var group: String = DEFAULT_GROUP,
    var pinned: Boolean = false,
    var archived: Boolean = false,
    var thresholdOverride: Int = 0,
    var order: Int = 0,
    var reminderMode: Int = REMINDER_FOLLOW,
    var windows: MutableList<TimeWindow> = mutableListOf(),
    /** 自定义条目：系统里没有这个应用，只能手动勾选完成 */
    var custom: Boolean = false
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("pkg", pkg)
        put("label", label)
        put("group", group)
        put("pinned", pinned)
        put("archived", archived)
        put("thr", thresholdOverride)
        put("order", order)
        put("rm", reminderMode)
        put("wins", JSONArray().apply { windows.forEach { put(it.toJson()) } })
        put("cus", custom)
    }

    companion object {
        fun fromJson(o: JSONObject): TrackedApp = TrackedApp(
            pkg = o.getString("pkg"),
            label = o.optString("label", o.getString("pkg")),
            group = o.optString("group", DEFAULT_GROUP),
            pinned = o.optBoolean("pinned", false),
            archived = o.optBoolean("archived", false),
            thresholdOverride = o.optInt("thr", 0),
            order = o.optInt("order", 0),
            reminderMode = o.optInt("rm", REMINDER_FOLLOW),
            windows = mutableListOf<TimeWindow>().also { list ->
                o.optJSONArray("wins")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        arr.optJSONObject(i)?.let { list.add(TimeWindow.fromJson(it)) }
                    }
                }
            },
            custom = o.optBoolean("cus", false)
        )
    }
}

data class DayStat(
    var minutes: Int = 0,
    var manualDone: Boolean = false,
    var skipped: Boolean = false,
    /** 当日最后一次被提醒的 epoch 毫秒，用于同一款游戏的提醒冷却 */
    var lastNotifyAt: Long = 0
) {
    fun isDone(threshold: Int): Boolean = manualDone || minutes >= threshold

    fun toJson(): JSONObject = JSONObject().apply {
        put("m", minutes)
        put("d", manualDone)
        put("s", skipped)
        put("nt", lastNotifyAt)
    }

    companion object {
        fun fromJson(o: JSONObject): DayStat = DayStat(
            minutes = o.optInt("m", 0),
            manualDone = o.optBoolean("d", false),
            skipped = o.optBoolean("s", false),
            lastNotifyAt = o.optLong("nt", 0)
        )
    }
}

data class DayRecord(
    val date: String,
    val stats: MutableMap<String, DayStat> = mutableMapOf()
) {
    fun toJson(): JSONObject = JSONObject().apply {
        stats.forEach { (pkg, st) -> put(pkg, st.toJson()) }
    }
}

data class Settings(
    var windowStart: String = "20:00",
    var windowEnd: String = "23:00",
    var intervalMinutes: Int = 30,
    var defaultThreshold: Int = 5,
    var notifyEnabled: Boolean = true,
    var lastNotifiedDay: String = "",
    var lastNotifiedSlot: String = "",
    var lastAddGroup: String = DEFAULT_GROUP
) {
    /** 全局默认窗口；配置非法时返回 null */
    fun defaultWindow(): TimeWindow? {
        val s = DateUtils.parseTime(windowStart) ?: return null
        val e = DateUtils.parseTime(windowEnd) ?: return null
        if (!e.isAfter(s)) return null
        return TimeWindow(windowStart, windowEnd)
    }

    fun toJson(): JSONObject = JSONObject().apply {
        put("ws", windowStart)
        put("we", windowEnd)
        put("iv", intervalMinutes)
        put("th", defaultThreshold)
        put("ne", notifyEnabled)
        put("lnd", lastNotifiedDay)
        put("lns", lastNotifiedSlot)
        put("lag", lastAddGroup)
    }

    companion object {
        fun fromJson(o: JSONObject): Settings = Settings(
            windowStart = o.optString("ws", "20:00"),
            windowEnd = o.optString("we", "23:00"),
            intervalMinutes = o.optInt("iv", 30),
            defaultThreshold = o.optInt("th", 5),
            notifyEnabled = o.optBoolean("ne", true),
            lastNotifiedDay = o.optString("lnd", ""),
            lastNotifiedSlot = o.optString("lns", ""),
            lastAddGroup = o.optString("lag", DEFAULT_GROUP)
        )
    }
}

data class AppState(
    val revision: Int = 0,
    val apps: MutableList<TrackedApp> = mutableListOf(),
    val groups: MutableList<String> = mutableListOf(DEFAULT_GROUP),
    val collapsed: MutableList<String> = mutableListOf(),
    val records: MutableMap<String, DayRecord> = mutableMapOf(),
    val settings: Settings = Settings()
) {
    fun thresholdFor(app: TrackedApp): Int =
        if (app.thresholdOverride in 1..120) app.thresholdOverride else settings.defaultThreshold

    fun dayOf(date: String): DayRecord = records.getOrPut(date) { DayRecord(date) }

    fun statOf(date: String, pkg: String): DayStat = dayOf(date).stats.getOrPut(pkg) { DayStat() }

    fun appOf(pkg: String): TrackedApp? = apps.firstOrNull { it.pkg == pkg }

    fun activeApps(): List<TrackedApp> = apps.filter { !it.archived }

    fun isCollapsed(group: String): Boolean = collapsed.contains(group)

    /** 某分组今天的总前台分钟数 */
    fun groupMinutesToday(date: String, group: String): Int =
        apps.filter { it.group == group && !it.archived }.sumOf { statOf(date, it.pkg).minutes }

    /** 某分组在已保存记录（最多 90 天）里的累计分钟数 */
    fun groupMinutesTotal(group: String): Int {
        val pkgs = apps.filter { it.group == group }.map { it.pkg }
        if (pkgs.isEmpty()) return 0
        var sum = 0
        records.values.forEach { rec ->
            pkgs.forEach { pkg -> sum += rec.stats[pkg]?.minutes ?: 0 }
        }
        return sum
    }

    fun appsOfGroup(group: String, includeArchived: Boolean = true): List<TrackedApp> =
        orderedForDisplay(includeArchived = true).filter { it.group == group && (includeArchived || !it.archived) }

    /** 某个分组今天的 (已完成, 目标数)，跳过的游戏不计入目标 */
    fun groupProgress(date: String, group: String): Pair<Int, Int> {
        val list = apps.filter { it.group == group && !it.archived }
        var done = 0
        var target = 0
        list.forEach { app ->
            val st = statOf(date, app.pkg)
            if (st.skipped) return@forEach
            target++
            if (st.isDone(thresholdFor(app))) done++
        }
        return done to target
    }

    /** 置顶优先 → 分组顺序 → 组内手动顺序 */
    fun orderedForDisplay(includeArchived: Boolean = false): List<TrackedApp> {
        val groupIndex = groups.withIndex().associate { (i, g) -> g to i }
        return apps
            .filter { includeArchived || !it.archived }
            .sortedWith(
                compareByDescending<TrackedApp> { if (it.pinned) 1 else 0 }
                    .thenBy { groupIndex[it.group] ?: (groups.size + 1) }
                    .thenBy { it.order }
                    .thenBy { it.label }
            )
    }

    fun pending(date: String): List<TrackedApp> =
        orderedForDisplay().filter { app ->
            val st = statOf(date, app.pkg)
            !st.isDone(thresholdFor(app)) && !st.skipped
        }

    /** 这款游戏生效的提醒时间段；空列表表示不提醒 */
    fun windowsFor(app: TrackedApp): List<TimeWindow> {
        if (app.archived) return emptyList()
        val fallback = listOfNotNull(settings.defaultWindow())
        return when (app.reminderMode) {
            REMINDER_OFF -> emptyList()
            REMINDER_CUSTOM -> app.windows.filter { it.isValid() }.ifEmpty { fallback }
            else -> fallback
        }
    }

    /** 所有参与提醒的游戏时间段并集 */
    fun reminderWindows(): List<TimeWindow> =
        apps.filter { !it.archived }.flatMap { windowsFor(it) }.distinct()

    fun isInReminderWindow(app: TrackedApp, t: LocalTime): Boolean =
        windowsFor(app).any { it.contains(t) }

    /** 今天还有需要提醒的未完成项吗（与是否在窗口内、是否在冷却期无关） */
    fun hasReminderPending(date: String): Boolean =
        orderedForDisplay().any { app ->
            val st = statOf(date, app.pkg)
            !st.isDone(thresholdFor(app)) && !st.skipped && windowsFor(app).isNotEmpty()
        }

    /** 此刻在自己的窗口内、未完成、未跳过的游戏（不看冷却期，用于用户主动操作后的刷新） */
    fun pendingInWindow(date: String, time: LocalTime): List<TrackedApp> =
        orderedForDisplay().filter { app ->
            val st = statOf(date, app.pkg)
            !st.isDone(thresholdFor(app)) && !st.skipped && isInReminderWindow(app, time)
        }

    /** 此刻该提醒的游戏：在窗口内 + 不在 60 分钟冷却期内 */
    fun pendingNow(
        date: String,
        time: LocalTime,
        nowMs: Long = System.currentTimeMillis()
    ): List<TrackedApp> =
        pendingInWindow(date, time).filter { app ->
            nowMs - statOf(date, app.pkg).lastNotifyAt >= NOTIFY_GAP_MS
        }

    /** 记录这批游戏刚被提醒的时间，用于冷却 */
    fun markNotified(date: String, pkgs: List<String>, at: Long = System.currentTimeMillis()) {
        pkgs.forEach { statOf(date, it).lastNotifyAt = at }
    }

    /** 长按菜单里的提醒摘要文案 */
    fun reminderSummary(app: TrackedApp): String {
        if (app.archived) return "已归档"
        if (app.reminderMode == REMINDER_OFF) return "已关闭"
        val global = "${settings.windowStart}–${settings.windowEnd}"
        if (app.reminderMode == REMINDER_CUSTOM) {
            val own = app.windows.filter { it.isValid() }.joinToString("、") { it.label() }
            if (own.isNotEmpty()) return own
        }
        return "跟随全局（$global）"
    }

    /** 今日页行内的提醒时间小标签 */
    fun reminderChipLabel(app: TrackedApp): String {
        if (app.reminderMode == REMINDER_OFF) return "不提醒"
        if (app.reminderMode == REMINDER_CUSTOM) {
            val ws = app.windows.filter { it.isValid() }
            when {
                ws.size == 1 -> return "${ws[0].start}–${ws[0].end}"
                ws.size > 1 -> return "${ws[0].start} 等 ${ws.size} 段"
            }
        }
        return "${settings.windowStart}–${settings.windowEnd}"
    }

    fun doneCount(date: String): Int = orderedForDisplay().count { !statOf(date, it.pkg).skipped && statOf(date, it.pkg).isDone(thresholdFor(it)) }

    fun targetCount(date: String): Int = orderedForDisplay().count { !statOf(date, it.pkg).skipped }

    fun toJsonText(): String {
        val root = JSONObject()
        root.put("v", 1)
        root.put("apps", JSONArray().apply { apps.forEach { put(it.toJson()) } })
        root.put("groups", JSONArray().apply { groups.forEach { put(it) } })
        root.put("collapsed", JSONArray().apply { collapsed.forEach { put(it) } })
        root.put("records", JSONObject().apply {
            records.forEach { (date, rec) -> put(date, rec.toJson()) }
        })
        root.put("settings", settings.toJson())
        return root.toString()
    }

    companion object {
        fun fromJsonText(text: String): AppState {
            val root = JSONObject(text)
            val apps = mutableListOf<TrackedApp>()
            root.optJSONArray("apps")?.let { arr ->
                for (i in 0 until arr.length()) apps.add(TrackedApp.fromJson(arr.getJSONObject(i)))
            }
            val groups = mutableListOf<String>()
            root.optJSONArray("groups")?.let { arr ->
                for (i in 0 until arr.length()) groups.add(arr.getString(i))
            }
            if (groups.isEmpty()) groups.add(DEFAULT_GROUP)
            val collapsed = mutableListOf<String>()
            root.optJSONArray("collapsed")?.let { arr ->
                for (i in 0 until arr.length()) collapsed.add(arr.getString(i))
            }
            val records = mutableMapOf<String, DayRecord>()
            root.optJSONObject("records")?.let { obj ->
                obj.keys().forEach { date ->
                    val rec = DayRecord(date)
                    val statsObj = obj.optJSONObject(date)
                    statsObj?.keys()?.forEach { pkg ->
                        statsObj.optJSONObject(pkg)?.let { rec.stats[pkg] = DayStat.fromJson(it) }
                    }
                    records[date] = rec
                }
            }
            val settings = root.optJSONObject("settings")?.let { Settings.fromJson(it) } ?: Settings()
            return AppState(
                revision = 0,
                apps = apps,
                groups = groups,
                collapsed = collapsed,
                records = records,
                settings = settings
            )
        }
    }
}
