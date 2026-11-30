package com.gamescheck.app.data

import org.json.JSONArray
import org.json.JSONObject

const val DEFAULT_GROUP = "每日必登"

data class TrackedApp(
    val pkg: String,
    var label: String,
    var group: String = DEFAULT_GROUP,
    var pinned: Boolean = false,
    var archived: Boolean = false,
    var thresholdOverride: Int = 0,
    var order: Int = 0
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("pkg", pkg)
        put("label", label)
        put("group", group)
        put("pinned", pinned)
        put("archived", archived)
        put("thr", thresholdOverride)
        put("order", order)
    }

    companion object {
        fun fromJson(o: JSONObject): TrackedApp = TrackedApp(
            pkg = o.getString("pkg"),
            label = o.optString("label", o.getString("pkg")),
            group = o.optString("group", DEFAULT_GROUP),
            pinned = o.optBoolean("pinned", false),
            archived = o.optBoolean("archived", false),
            thresholdOverride = o.optInt("thr", 0),
            order = o.optInt("order", 0)
        )
    }
}

data class DayStat(
    var minutes: Int = 0,
    var manualDone: Boolean = false,
    var skipped: Boolean = false
) {
    fun isDone(threshold: Int): Boolean = manualDone || minutes >= threshold

    fun toJson(): JSONObject = JSONObject().apply {
        put("m", minutes)
        put("d", manualDone)
        put("s", skipped)
    }

    companion object {
        fun fromJson(o: JSONObject): DayStat = DayStat(
            minutes = o.optInt("m", 0),
            manualDone = o.optBoolean("d", false),
            skipped = o.optBoolean("s", false)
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
