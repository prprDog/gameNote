package com.gamescheck.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Divider
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.gamescheck.app.data.AppScanner
import com.gamescheck.app.data.DEFAULT_GROUP
import com.gamescheck.app.data.InstalledApp
import com.gamescheck.app.data.MAX_REMINDER_WINDOWS
import com.gamescheck.app.data.REMINDER_CUSTOM
import com.gamescheck.app.data.REMINDER_FOLLOW
import com.gamescheck.app.data.REMINDER_OFF
import com.gamescheck.app.data.Store
import com.gamescheck.app.data.Tasks
import com.gamescheck.app.data.TimeWindow
import com.gamescheck.app.data.TrackedApp
import com.gamescheck.app.notify.ReminderScheduler
import com.gamescheck.app.util.DateUtils
import java.time.LocalTime

@Composable
fun AddGamesDialog(onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val scanned = remember { AppScanner.scan(ctx) }
    val state = Store.state.collectAsState().value
    val existing = remember { state.apps.map { it.pkg }.toSet() }
    var query by remember { mutableStateOf("") }
    val selected = remember { mutableStateMapOf<String, InstalledApp>() }
    var targetGroup by remember {
        mutableStateOf(
            state.settings.lastAddGroup.takeIf { state.groups.contains(it) }
                ?: state.groups.firstOrNull() ?: DEFAULT_GROUP
        )
    }
    var newGroupOpen by remember { mutableStateOf(false) }
    var customOpen by remember { mutableStateOf(false) }

    val filtered = scanned.filter { item ->
        item.pkg !in existing && (
            query.isBlank() ||
                item.label.contains(query.trim(), ignoreCase = true) ||
                item.pkg.contains(query.trim(), ignoreCase = true)
            )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("添加游戏") },
        text = {
            Column {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    label = { Text("搜索应用名 / 包名") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "加入分组",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(4.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(state.groups) { g ->
                        FilterChip(
                            selected = g == targetGroup,
                            onClick = { targetGroup = g },
                            label = {
                                Text(
                                    g,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        )
                    }
                    item {
                        FilterChip(
                            selected = false,
                            onClick = { newGroupOpen = true },
                            label = {
                                Text(
                                    "+ 新建",
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "已选 ${selected.size} 款 · 共 ${filtered.size} 个可选",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { customOpen = true }) {
                        Text("＋ 自定义")
                    }
                }
                LazyColumn(Modifier.heightIn(max = 300.dp)) {
                    items(filtered, key = { it.pkg }) { item ->
                        val checked = selected.containsKey(item.pkg)
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (checked) selected.remove(item.pkg)
                                    else selected[item.pkg] = item
                                }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AppIcon(item.pkg, 30.dp)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    item.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    if (item.isGame) "游戏 · ${item.pkg}" else item.pkg,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { on ->
                                    if (on) selected[item.pkg] = item else selected.remove(item.pkg)
                                }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    Tasks.addApps(ctx, selected.values.toList(), targetGroup)
                    Tasks.setLastAddGroup(ctx, targetGroup)
                    onDismiss()
                }
            ) {
                Text(
                    "添加到「$targetGroup」",
                    textAlign = TextAlign.Center
                )
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )

    if (newGroupOpen) {
        NewGroupDialog(
            onDismiss = { newGroupOpen = false },
            onCreated = { name ->
                targetGroup = name
                newGroupOpen = false
            }
        )
    }
    if (customOpen) {
        AddCustomAppDialog(
            initialGroup = targetGroup,
            onDismiss = { customOpen = false },
            onCreated = { customOpen = false }
        )
    }
}

/** 添加一个手机上不存在的游戏/平台；只能手动勾选完成 */
@Composable
fun AddCustomAppDialog(
    initialGroup: String,
    onDismiss: () -> Unit,
    onCreated: () -> Unit
) {
    val ctx = LocalContext.current
    val state = Store.state.collectAsState().value
    var name by remember { mutableStateOf("") }
    var group by remember { mutableStateOf(initialGroup) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("添加自定义应用") },
        text = {
            Column {
                Text(
                    "手机上找不到的游戏/平台也能记：不会统计时长，只能手动勾选完成。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    label = { Text("名字，例如 主机·艾尔登法环") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "加入分组",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(4.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(state.groups) { g ->
                        FilterChip(
                            selected = g == group,
                            onClick = { group = g },
                            label = { Text(g) }
                        )
                    }
                }
                error?.let {
                    Spacer(Modifier.height(6.dp))
                    Text(it, color = Color(0xFFD9534F), style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val n = name.trim()
                when {
                    n.isEmpty() -> error = "名字不能为空"
                    Store.snapshot().apps.any { it.label.equals(n, ignoreCase = true) } ->
                        error = "已经有同名的条目了"
                    else -> {
                        Tasks.addCustomApp(ctx, n, group)
                        onCreated()
                    }
                }
            }) { Text("添加") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

/** 重命名条目（目前只对自定义应用开放） */
@Composable
fun RenameAppDialog(app: TrackedApp, onDismiss: () -> Unit, onDone: () -> Unit) {
    val ctx = LocalContext.current
    var name by remember { mutableStateOf(app.label) }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("重命名") },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    label = { Text("名字") },
                    modifier = Modifier.fillMaxWidth()
                )
                error?.let {
                    Spacer(Modifier.height(6.dp))
                    Text(it, color = Color(0xFFD9534F), style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                when {
                    name.trim().isEmpty() -> error = "名字不能为空"
                    Tasks.renameApp(ctx, app.pkg, name) -> onDone()
                    else -> error = "已经有同名的条目了"
                }
            }) { Text("保存") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

@Composable
fun RemoveAppDialog(app: TrackedApp, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("移除「${app.label}」") },
        text = {
            Column {
                Text(
                    "选择移除方式",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(4.dp))
                MenuAction("从清单移除（保留历史记录）") {
                    Tasks.removeKeepHistory(ctx, app.pkg)
                    onDismiss()
                }
                MenuAction("彻底删除（连同历史记录）", danger = true) {
                    Tasks.remove(ctx, app.pkg)
                    onDismiss()
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

@Composable
fun NewGroupDialog(onDismiss: () -> Unit, onCreated: (String) -> Unit) {
    val ctx = LocalContext.current
    var name by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("新建分组") },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    label = { Text("分组名") },
                    modifier = Modifier.fillMaxWidth()
                )
                error?.let {
                    Spacer(Modifier.height(6.dp))
                    Text(it, color = Color(0xFFD9534F), style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val n = name.trim()
                when {
                    n.isEmpty() -> error = "名字不能为空"
                    Store.snapshot().groups.contains(n) -> error = "已经有这个分组了"
                    else -> {
                        Tasks.addGroup(ctx, n)
                        onCreated(n)
                    }
                }
            }) { Text("创建") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

@Composable
fun GroupMenuDialog(group: String, onDismiss: () -> Unit, onManageGroups: () -> Unit) {
    val ctx = LocalContext.current
    val state = Store.state.collectAsState().value
    val index = state.groups.indexOf(group)
    var renaming by remember { mutableStateOf(false) }
    var creating by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(group, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                MenuAction("上移") {
                    Tasks.moveGroup(ctx, group, true)
                    onDismiss()
                }
                MenuAction("下移") {
                    Tasks.moveGroup(ctx, group, false)
                    onDismiss()
                }
                MenuAction("重命名") { renaming = true }
                MenuAction("新建分组…") { creating = true }
                MenuAction("分组管理…") { onManageGroups() }
                if (index < 0) {
                    Text(
                        "分组不存在",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("关闭") } }
    )

    if (renaming) {
        RenameGroupDialog(
            old = group,
            onDismiss = { renaming = false },
            onDone = {
                renaming = false
                onDismiss()
            }
        )
    }
    if (creating) {
        NewGroupDialog(
            onDismiss = { creating = false },
            onCreated = {
                creating = false
                onDismiss()
            }
        )
    }
}

@Composable
fun RenameGroupDialog(old: String, onDismiss: () -> Unit, onDone: () -> Unit) {
    val ctx = LocalContext.current
    var name by remember { mutableStateOf(old) }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("重命名分组") },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                error?.let {
                    Spacer(Modifier.height(6.dp))
                    Text(it, color = Color(0xFFD9534F), style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val n = name.trim()
                when {
                    n.isEmpty() -> error = "名字不能为空"
                    n != old && Store.snapshot().groups.contains(n) -> error = "已经有这个分组了"
                    else -> {
                        Tasks.renameGroup(ctx, old, n)
                        onDone()
                    }
                }
            }) { Text("保存") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

@Composable
fun AppMenuDialog(app: TrackedApp, onDismiss: () -> Unit, onManageGroups: () -> Unit) {
    val ctx = LocalContext.current
    val state = Store.state.collectAsState().value
    val today = DateUtils.todayKey()
    val stat = state.statOf(today, app.pkg)
    val threshold = state.thresholdFor(app)
    var groupPick by remember { mutableStateOf(false) }
    var reminderEdit by remember { mutableStateOf(false) }
    var renameEdit by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(app.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                MenuAction(if (stat.isDone(threshold)) "取消完成标记" else "标记完成") {
                    Tasks.toggleManualDone(ctx, app.pkg)
                    onDismiss()
                }
                MenuAction(if (stat.skipped) "取消今日跳过" else "今日跳过（不再提醒）") {
                    Tasks.toggleSkip(ctx, app.pkg)
                    onDismiss()
                }
                MenuAction(if (app.pinned) "取消置顶" else "置顶") {
                    Tasks.togglePin(ctx, app.pkg)
                    onDismiss()
                }
                MenuAction("上移") {
                    Tasks.move(ctx, app.pkg, true)
                    onDismiss()
                }
                MenuAction("下移") {
                    Tasks.move(ctx, app.pkg, false)
                    onDismiss()
                }
                MenuAction("分组：${app.group}") { groupPick = true }
                if (app.custom) MenuAction("重命名") { renameEdit = true }
                MenuAction("提醒与完成：${state.reminderSummary(app)}") { reminderEdit = true }
                MenuAction(if (app.archived) "取消归档" else "归档（不再提醒）") {
                    Tasks.toggleArchive(ctx, app.pkg)
                    onDismiss()
                }
                MenuAction("分组管理…") { onManageGroups() }
                MenuAction("移除这款游戏", danger = true) {
                    Tasks.remove(ctx, app.pkg)
                    onDismiss()
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("关闭") } }
    )

    if (groupPick) {
        GroupPickDialog(
            current = app.group,
            onDismiss = { groupPick = false },
            onPicked = { group ->
                Tasks.setGroup(ctx, app.pkg, group)
                groupPick = false
                onDismiss()
            }
        )
    }
    if (reminderEdit) {
        ReminderSettingsDialog(
            app = app,
            onDismiss = { reminderEdit = false },
            onSaved = {
                reminderEdit = false
                onDismiss()
            }
        )
    }
    if (renameEdit) {
        RenameAppDialog(
            app = app,
            onDismiss = { renameEdit = false },
            onDone = {
                renameEdit = false
                onDismiss()
            }
        )
    }
}

/**
 * 单款游戏的「提醒与完成」设置：
 * 提醒方式（跟随全局 / 自定义时间段 / 关闭）+ 完成阈值。
 */
@Composable
fun ReminderSettingsDialog(app: TrackedApp, onDismiss: () -> Unit, onSaved: () -> Unit) {
    val ctx = LocalContext.current
    val state = Store.state.collectAsState().value
    val global = state.settings
    var mode by remember { mutableStateOf(app.reminderMode) }
    var rows by remember {
        mutableStateOf(
            (if (app.windows.isNotEmpty()) app.windows
            else listOf(TimeWindow(global.windowStart, global.windowEnd)))
                .map { it.start to it.end }
        )
    }
    var thresholdText by remember {
        mutableStateOf(if (app.thresholdOverride in 1..60) app.thresholdOverride.toString() else "")
    }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                "「${app.label}」提醒与完成",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    "提醒方式",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                listOf(
                    REMINDER_FOLLOW to "跟随全局（${global.windowStart}–${global.windowEnd}）",
                    REMINDER_CUSTOM to "自定义时间段",
                    REMINDER_OFF to "关闭提醒（仍计入完成）"
                ).forEach { (value, label) ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { mode = value }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = mode == value, onClick = { mode = value })
                        Text(label, style = MaterialTheme.typography.bodyMedium)
                    }
                }

                if (mode == REMINDER_CUSTOM) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "时间段（最多 $MAX_REMINDER_WINDOWS 段，不支持跨午夜）",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    rows.forEachIndexed { i, row ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OutlinedTextField(
                                value = row.first,
                                onValueChange = { v ->
                                    rows = rows.toMutableList()
                                        .also { it[i] = v to row.second }
                                },
                                singleLine = true,
                                label = { Text("开始") },
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = row.second,
                                onValueChange = { v ->
                                    rows = rows.toMutableList()
                                        .also { it[i] = row.first to v }
                                },
                                singleLine = true,
                                label = { Text("结束") },
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = {
                                rows = rows.filterIndexed { idx, _ -> idx != i }
                            }) { Text("删") }
                        }
                    }
                    TextButton(
                        onClick = {
                            rows = rows + (global.windowStart to global.windowEnd)
                        },
                        enabled = rows.size < MAX_REMINDER_WINDOWS
                    ) { Text("＋ 添加时间段") }
                }

                Spacer(Modifier.height(6.dp))
                Divider()
                Spacer(Modifier.height(8.dp))
                if (app.custom) {
                    Text(
                        "自定义应用没有系统时长，只能手动勾选完成（滑动该行或长按菜单）。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Text(
                        "完成阈值",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        "该游戏今天累计前台超过此分钟数即自动打勾",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(listOf(3, 5, 10, 15, 30)) { v ->
                            FilterChip(
                                selected = thresholdText == v.toString(),
                                onClick = { thresholdText = v.toString() },
                                label = { Text("$v′", maxLines = 1) }
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = thresholdText,
                        onValueChange = { thresholdText = it.filter { c -> c.isDigit() } },
                        singleLine = true,
                        label = { Text("分钟（1–60），留空跟随全局") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    TextButton(onClick = { thresholdText = "" }) {
                        Text("跟随全局（${global.defaultThreshold}′）")
                    }
                }

                error?.let {
                    Spacer(Modifier.height(6.dp))
                    Text(it, color = Color(0xFFD9534F), style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                var err: String? = null
                val windows = ArrayList<TimeWindow>()
                if (mode == REMINDER_CUSTOM) {
                    if (rows.isEmpty()) {
                        err = "至少添加一个时间段"
                    }
                    rows.forEach { row ->
                        val st = DateUtils.parseTime(row.first)
                        val en = DateUtils.parseTime(row.second)
                        if (st == null || en == null) {
                            err = "时间格式不对，例如 20:00"
                        } else if (!en.isAfter(st)) {
                            err = "结束时间必须晚于开始时间（不支持跨午夜）"
                        } else {
                            windows.add(
                                TimeWindow(DateUtils.formatTime(st), DateUtils.formatTime(en))
                            )
                        }
                    }
                    if (err == null) {
                        val sorted = windows.sortedBy { it.startTime ?: LocalTime.MAX }
                        for (i in 1 until sorted.size) {
                            val prevEnd = sorted[i - 1].endTime
                            val curStart = sorted[i].startTime
                            if (prevEnd != null && curStart != null && curStart.isBefore(prevEnd)) {
                                err = "时间段之间不能重叠"
                                break
                            }
                        }
                    }
                }
                // 自定义应用没有时长，阈值保持原值不动
                val threshold = when {
                    app.custom -> app.thresholdOverride
                    thresholdText.isEmpty() -> 0
                    else -> thresholdText.toIntOrNull()
                }
                if (err == null && !app.custom) {
                    if (threshold == null || (threshold != 0 && threshold !in 1..60)) {
                        err = "阈值请输入 1–60 之间的数字"
                    }
                }
                if (err != null) {
                    error = err
                    return@TextButton
                }
                // 非自定义模式保留此前保存过的时间段，方便以后切回来
                val toSave = if (mode == REMINDER_CUSTOM) windows else app.windows
                Tasks.setReminder(ctx, app.pkg, mode, toSave)
                Tasks.setThreshold(ctx, app.pkg, threshold ?: 0)
                ReminderScheduler.schedule(ctx)
                onSaved()
            }) { Text("保存") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

@Composable
private fun MenuAction(text: String, danger: Boolean = false, onClick: () -> Unit) {
    Text(
        text,
        style = MaterialTheme.typography.bodyLarge,
        color = if (danger) Color(0xFFD9534F) else MaterialTheme.colorScheme.onSurface,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp)
    )
}

@Composable
fun GroupPickDialog(current: String, onDismiss: () -> Unit, onPicked: (String) -> Unit) {
    val state = Store.state.collectAsState().value
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("选择分组") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                state.groups.forEach { g ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { onPicked(g) }
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = g == current, onClick = { onPicked(g) })
                        Text(g)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

@Composable
fun TimeWindowDialog(onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val s = Store.snapshot().settings
    var start by remember { mutableStateOf(s.windowStart) }
    var end by remember { mutableStateOf(s.windowEnd) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("提醒时间窗口") },
        text = {
            Column {
                Text(
                    "只在窗口内提醒；窗口外不会打扰。格式 24 小时制 HH:mm",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = start,
                        onValueChange = { start = it },
                        singleLine = true,
                        label = { Text("开始") },
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = end,
                        onValueChange = { end = it },
                        singleLine = true,
                        label = { Text("结束") },
                        modifier = Modifier.weight(1f)
                    )
                }
                error?.let {
                    Spacer(Modifier.height(6.dp))
                    Text(it, color = Color(0xFFD9534F), style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val st = DateUtils.parseTime(start)
                val en = DateUtils.parseTime(end)
                if (st == null || en == null) {
                    error = "时间格式不对，例如 20:00"
                } else if (!en.isAfter(st)) {
                    error = "结束时间必须晚于开始时间（不支持跨午夜）"
                } else {
                    Store.update {
                        it.settings.windowStart = DateUtils.formatTime(st)
                        it.settings.windowEnd = DateUtils.formatTime(en)
                    }
                    ReminderScheduler.schedule(ctx)
                    onDismiss()
                }
            }) { Text("保存") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

@Composable
fun IntervalDialog(current: Int, onDismiss: () -> Unit, onPicked: (Int) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("检查间隔") },
        text = {
            Column {
                Text(
                    "窗口内每隔多久检查一次未完成项。同一款游戏两次提醒至少间隔 1 小时，避免连续轰炸。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                listOf(15, 30, 60).forEach { v ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { onPicked(v) }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = v == current, onClick = { onPicked(v) })
                        Text("每 $v 分钟")
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

@Composable
fun ThresholdDialog(
    initial: Int,
    title: String,
    allowFollow: Boolean,
    followValue: Int = 5,
    onDismiss: () -> Unit,
    onValue: (Int) -> Unit
) {
    var text by remember { mutableStateOf(if (initial in 1..120) initial.toString() else "") }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                Text(
                    "该游戏今天累计前台超过此分钟数即自动打勾",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(3, 5, 10, 15, 30).forEach { v ->
                        FilterChip(
                            selected = text == v.toString(),
                            onClick = { text = v.toString() },
                            label = { Text("$v′") }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.filter { c -> c.isDigit() } },
                    singleLine = true,
                    label = { Text("分钟（1–60）") },
                    modifier = Modifier.fillMaxWidth()
                )
                error?.let {
                    Spacer(Modifier.height(6.dp))
                    Text(it, color = Color(0xFFD9534F), style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (allowFollow && text.isEmpty()) {
                    onValue(0)
                } else {
                    val v = text.toIntOrNull()
                    if (v == null || v !in 1..60) error = "请输入 1–60 之间的数字"
                    else onValue(v)
                }
            }) { Text("保存") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (allowFollow) "跟随全局（$followValue′）" else "取消")
            }
        }
    )
}
