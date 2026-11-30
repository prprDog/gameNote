package com.gamescheck.app.data

import android.content.Context
import android.content.Intent
import com.gamescheck.app.notify.ReminderScheduler
import com.gamescheck.app.usage.TodaySync
import com.gamescheck.app.util.DateUtils
import com.gamescheck.app.widget.WidgetRenderer
import java.util.UUID

object Tasks {

    fun refreshAll(ctx: Context) {
        TodaySync.sync(ctx)
        WidgetRenderer.updateAll(ctx)
    }

    fun launch(ctx: Context, pkg: String) {
        val i = AppScanner.launchIntent(ctx, pkg) ?: return
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { ctx.startActivity(i) }
    }

    fun toggleManualDone(ctx: Context, pkg: String) {
        val today = DateUtils.todayKey()
        Store.update { it.statOf(today, pkg).manualDone = !it.statOf(today, pkg).manualDone }
        WidgetRenderer.updateAll(ctx)
    }

    fun toggleSkip(ctx: Context, pkg: String) {
        val today = DateUtils.todayKey()
        Store.update {
            val st = it.statOf(today, pkg)
            st.skipped = !st.skipped
        }
        WidgetRenderer.updateAll(ctx)
    }

    fun togglePin(ctx: Context, pkg: String) {
        Store.update { s -> s.appOf(pkg)?.pinned = !(s.appOf(pkg)?.pinned ?: false) }
        WidgetRenderer.updateAll(ctx)
    }

    fun toggleArchive(ctx: Context, pkg: String) {
        Store.update { s -> s.appOf(pkg)?.archived = !(s.appOf(pkg)?.archived ?: false) }
        WidgetRenderer.updateAll(ctx)
        ReminderScheduler.schedule(ctx)
    }

    fun move(ctx: Context, pkg: String, up: Boolean) {
        Store.update { s ->
            val app = s.appOf(pkg) ?: return@update
            val siblings = s.apps.filter { it.group == app.group && !it.archived }
                .sortedBy { it.order }
            val idx = siblings.indexOfFirst { it.pkg == pkg }
            if (idx < 0) return@update
            val otherIdx = if (up) idx - 1 else idx + 1
            if (otherIdx !in siblings.indices) return@update
            val other = siblings[otherIdx]
            val tmp = app.order
            app.order = other.order
            other.order = tmp
        }
        WidgetRenderer.updateAll(ctx)
    }

    fun setGroup(ctx: Context, pkg: String, group: String) {
        Store.update { s -> s.appOf(pkg)?.group = group }
        WidgetRenderer.updateAll(ctx)
    }

    fun setThreshold(ctx: Context, pkg: String, minutes: Int) {
        Store.update { s -> s.appOf(pkg)?.thresholdOverride = minutes }
        WidgetRenderer.updateAll(ctx)
    }

    /** 保存单款游戏的提醒方式与自定义时间段 */
    fun setReminder(ctx: Context, pkg: String, mode: Int, windows: List<TimeWindow>) {
        Store.update { s ->
            s.appOf(pkg)?.let { app ->
                app.reminderMode = mode
                app.windows = windows.take(MAX_REMINDER_WINDOWS).toMutableList()
            }
        }
        WidgetRenderer.updateAll(ctx)
    }

    fun removeKeepHistory(ctx: Context, pkg: String) {
        Store.update { it.apps.removeAll { a -> a.pkg == pkg } }
        WidgetRenderer.updateAll(ctx)
    }

    fun remove(ctx: Context, pkg: String) {
        Store.update { s ->
            s.apps.removeAll { it.pkg == pkg }
            s.records.values.forEach { it.stats.remove(pkg) }
        }
        WidgetRenderer.updateAll(ctx)
    }

    fun addApps(ctx: Context, items: List<InstalledApp>, group: String = DEFAULT_GROUP) {
        if (items.isEmpty()) return
        Store.update { s ->
            var order = (s.apps.maxOfOrNull { it.order } ?: 0) + 1
            items.forEach { item ->
                if (s.apps.none { it.pkg == item.pkg }) {
                    s.apps.add(TrackedApp(pkg = item.pkg, label = item.label, group = group, order = order++))
                }
            }
        }
        WidgetRenderer.updateAll(ctx)
    }

    /** 添加一个不在手机上的自定义条目；名字为空或已存在同名时返回 false */
    fun addCustomApp(ctx: Context, label: String, group: String = DEFAULT_GROUP): Boolean {
        val name = label.trim()
        if (name.isEmpty()) return false
        if (Store.snapshot().apps.any { it.label.equals(name, ignoreCase = true) }) return false
        Store.update { s ->
            val order = (s.apps.maxOfOrNull { it.order } ?: 0) + 1
            s.apps.add(
                TrackedApp(
                    pkg = "custom:" + UUID.randomUUID(),
                    label = name,
                    group = group,
                    order = order,
                    custom = true
                )
            )
        }
        WidgetRenderer.updateAll(ctx)
        ReminderScheduler.schedule(ctx)
        return true
    }

    /** 重命名条目；名字为空或与其它条目重名时返回 false */
    fun renameApp(ctx: Context, pkg: String, label: String): Boolean {
        val name = label.trim()
        if (name.isEmpty()) return false
        if (Store.snapshot().apps.any { it.pkg != pkg && it.label.equals(name, ignoreCase = true) }) {
            return false
        }
        Store.update { s -> s.appOf(pkg)?.label = name }
        WidgetRenderer.updateAll(ctx)
        return true
    }

    fun toggleGroupCollapsed(ctx: Context, group: String) {
        Store.update { s ->
            if (s.collapsed.contains(group)) s.collapsed.remove(group) else s.collapsed.add(group)
        }
    }

    fun moveGroup(ctx: Context, group: String, up: Boolean) {
        Store.update { s ->
            val i = s.groups.indexOf(group)
            if (i < 0) return@update
            val j = if (up) i - 1 else i + 1
            if (j !in s.groups.indices) return@update
            val tmp = s.groups[i]
            s.groups[i] = s.groups[j]
            s.groups[j] = tmp
        }
        WidgetRenderer.updateAll(ctx)
    }

    fun setLastAddGroup(ctx: Context, group: String) {
        Store.update { it.settings.lastAddGroup = group }
    }

    fun addGroup(ctx: Context, name: String) {
        val n = name.trim()
        if (n.isEmpty()) return
        Store.update { s -> if (!s.groups.contains(n)) s.groups.add(n) }
    }

    fun renameGroup(ctx: Context, from: String, to: String) {
        val n = to.trim()
        if (n.isEmpty()) return
        Store.update { s ->
            val idx = s.groups.indexOf(from)
            if (idx < 0) return@update
            if (s.groups.contains(n)) return@update
            s.groups[idx] = n
            s.apps.filter { it.group == from }.forEach { it.group = n }
            if (s.collapsed.remove(from)) s.collapsed.add(n)
            if (s.settings.lastAddGroup == from) s.settings.lastAddGroup = n
        }
    }

    fun deleteGroup(ctx: Context, name: String) {
        Store.update { s ->
            if (s.groups.size <= 1) return@update
            s.groups.remove(name)
            s.collapsed.remove(name)
            val fallback = s.groups.firstOrNull() ?: DEFAULT_GROUP
            s.apps.filter { it.group == name }.forEach { it.group = fallback }
            if (s.settings.lastAddGroup == name) s.settings.lastAddGroup = fallback
        }
        WidgetRenderer.updateAll(ctx)
    }

    /** 删除分组但保留历史：组内游戏转成归档（不再提醒、不计入完成率，历史与连续天数保留） */
    fun deleteGroupKeepHistory(ctx: Context, group: String) {
        Store.update { s ->
            if (s.groups.size <= 1) return@update
            s.apps.filter { it.group == group }.forEach { it.archived = true }
            s.groups.remove(group)
            s.collapsed.remove(group)
            if (s.settings.lastAddGroup == group) {
                s.settings.lastAddGroup = s.groups.firstOrNull() ?: DEFAULT_GROUP
            }
        }
        WidgetRenderer.updateAll(ctx)
    }

    /** 彻底删除分组：组内游戏与历史记录一起删掉 */
    fun deleteGroupHard(ctx: Context, group: String) {
        Store.update { s ->
            if (s.groups.size <= 1) return@update
            val pkgs = s.apps.filter { it.group == group }.map { it.pkg }
            s.apps.removeAll { it.group == group }
            s.records.values.forEach { rec -> pkgs.forEach { rec.stats.remove(it) } }
            s.groups.remove(group)
            s.collapsed.remove(group)
            if (s.settings.lastAddGroup == group) {
                s.settings.lastAddGroup = s.groups.firstOrNull() ?: DEFAULT_GROUP
            }
        }
        WidgetRenderer.updateAll(ctx)
    }
}
