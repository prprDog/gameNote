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
import com.gamescheck.app.data.Store
import com.gamescheck.app.data.Tasks
import com.gamescheck.app.data.TrackedApp
import com.gamescheck.app.notify.ReminderScheduler
import com.gamescheck.app.util.DateUtils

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
                Text(
                    "已选 ${selected.size} 款 · 共 ${filtered.size} 个可选",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                LazyColumn(Modifier.heightIn(max = 340.dp)) {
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
                if (state.groups.size > 1) {
                    MenuAction("删除这个分组（游戏移到第一个组）", danger = true) {
                        Tasks.deleteGroup(ctx, group)
                        onDismiss()
                    }
                }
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
    var thresholdEdit by remember { mutableStateOf(false) }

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
                MenuAction(
                    "阈值：" + if (app.thresholdOverride in 1..120) "${app.thresholdOverride} 分钟"
                    else "跟随全局（$threshold 分钟）"
                ) { thresholdEdit = true }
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
    if (thresholdEdit) {
        ThresholdDialog(
            initial = app.thresholdOverride,
            title = "「${app.label}」的阈值",
            allowFollow = true,
            followValue = state.settings.defaultThreshold,
            onDismiss = { thresholdEdit = false }
        ) { value ->
            Tasks.setThreshold(ctx, app.pkg, value)
            thresholdEdit = false
            onDismiss()
        }
    }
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
fun GroupManagerDialog(onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val state = Store.state.collectAsState().value
    var newName by remember { mutableStateOf("") }
    var renaming by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("分组管理") },
        text = {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        singleLine = true,
                        label = { Text("新分组名") },
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    TextButton(onClick = {
                        Tasks.addGroup(ctx, newName)
                        newName = ""
                    }) { Text("添加") }
                }
                Spacer(Modifier.height(8.dp))
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    state.groups.forEachIndexed { index, g ->
                        val count = state.apps.count { it.group == g }
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "$g（$count）",
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            CompactButton("↑", enabled = index > 0) {
                                Tasks.moveGroup(ctx, g, true)
                            }
                            CompactButton("↓", enabled = index < state.groups.size - 1) {
                                Tasks.moveGroup(ctx, g, false)
                            }
                            CompactButton("改名") { renaming = g }
                            CompactButton("删除") { Tasks.deleteGroup(ctx, g) }
                        }
                        Divider(color = MaterialTheme.colorScheme.surfaceVariant)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("完成") } }
    )

    renaming?.let { old ->
        RenameGroupDialog(
            old = old,
            onDismiss = { renaming = null },
            onDone = { renaming = null }
        )
    }
}

@Composable
private fun CompactButton(text: String, enabled: Boolean = true, onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        enabled = enabled,
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
    ) {
        Text(text, style = MaterialTheme.typography.labelMedium)
    }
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
        title = { Text("提醒间隔") },
        text = {
            Column {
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
