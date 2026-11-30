package com.gamescheck.app.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Divider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.gamescheck.app.data.AppState
import com.gamescheck.app.data.AppScanner
import com.gamescheck.app.data.Tasks
import com.gamescheck.app.data.TrackedApp
import com.gamescheck.app.util.DateUtils
import java.util.Locale

private fun fmtMinutes(minutes: Int): String = when {
    minutes <= 0 -> "0 分钟"
    minutes < 60 -> "$minutes 分钟"
    else -> String.format(Locale.US, "%.1f 小时", minutes / 60f)
}

@Composable
fun GroupManagementScreen(state: AppState, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val today = DateUtils.todayKey()
    var newName by remember { mutableStateOf("") }
    var expandGroup by remember { mutableStateOf<String?>(null) }
    var renameTarget by remember { mutableStateOf<String?>(null) }
    var deleteTarget by remember { mutableStateOf<String?>(null) }
    var scrollToNew by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    BackHandler { onBack() }

    LaunchedEffect(state.groups.size) {
        if (scrollToNew && state.groups.isNotEmpty()) {
            runCatching { listState.animateScrollToItem(state.groups.size - 1) }
            scrollToNew = false
        }
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, end = 16.dp, top = 8.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Default.ArrowBack, contentDescription = "返回")
            }
            Text("分组管理", style = MaterialTheme.typography.titleLarge)
        }

        Card(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Row(
                Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    singleLine = true,
                    label = { Text("新分组名") },
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                TextButton(onClick = {
                    val n = newName.trim()
                    when {
                        n.isEmpty() -> Unit
                        state.groups.contains(n) ->
                            Toast.makeText(ctx, "已经有这个分组了", Toast.LENGTH_SHORT).show()

                        else -> {
                            Tasks.addGroup(ctx, n)
                            newName = ""
                            expandGroup = n
                            scrollToNew = true
                            Toast.makeText(ctx, "已添加分组「$n」", Toast.LENGTH_SHORT).show()
                        }
                    }
                }) { Text("添加") }
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp, 6.dp, 16.dp, 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            itemsIndexed(state.groups) { index, group ->
                val apps = state.appsOfGroup(group)
                val todayMinutes = state.groupMinutesToday(today, group)
                val totalMinutes = state.groupMinutesTotal(group)
                val expanded = expandGroup == group

                Card(
                    Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(Modifier.padding(14.dp)) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable { expandGroup = if (expanded) null else group },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                group,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                "${apps.size} 款",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.width(6.dp))
                            Icon(
                                if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                contentDescription = if (expanded) "收起" else "展开",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(Modifier.padding(top = 4.dp))
                        Text(
                            "今日 ${fmtMinutes(todayMinutes)} · 累计 ${fmtMinutes(totalMinutes)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.padding(top = 2.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CompactAction("↑", enabled = index > 0) { Tasks.moveGroup(ctx, group, true) }
                            CompactAction("↓", enabled = index < state.groups.size - 1) {
                                Tasks.moveGroup(ctx, group, false)
                            }
                            Spacer(Modifier.weight(1f))
                            CompactAction("改名") { renameTarget = group }
                            CompactAction(
                                "删除",
                                color = Color(0xFFD9534F)
                            ) { deleteTarget = group }
                        }

                        if (expanded) {
                            Spacer(Modifier.padding(top = 6.dp))
                            Divider(color = MaterialTheme.colorScheme.surfaceVariant)
                            if (apps.isEmpty()) {
                                Text(
                                    "这个分组还没有游戏",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(vertical = 10.dp)
                                )
                            } else {
                                apps.forEach { app -> GroupGameRow(app, state, today) }
                            }
                        }
                    }
                }
            }
        }
    }

    renameTarget?.let { old ->
        RenameGroupDialog(
            old = old,
            onDismiss = { renameTarget = null },
            onDone = { renameTarget = null }
        )
    }

    deleteTarget?.let { group ->
        val count = state.apps.count { it.group == group }
        DeleteGroupDialog(
            group = group,
            count = count,
            onDismiss = { deleteTarget = null }
        )
    }
}

@Composable
private fun GroupGameRow(app: TrackedApp, state: AppState, today: String) {
    val ctx = LocalContext.current
    val minutes = state.statOf(today, app.pkg).minutes
    Row(
        Modifier
            .fillMaxWidth()
            .clickable {
                if (AppScanner.isInstalled(ctx, app.pkg)) Tasks.launch(ctx, app.pkg)
            }
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppIcon(app.pkg, 28.dp, if (app.archived) 0.45f else 1f, label = app.label, custom = app.custom)
        Spacer(Modifier.width(10.dp))
        Text(
            app.label,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (app.archived) {
            Text(
                "已归档",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.width(8.dp))
        }
        Text(
            if (minutes > 0) "${minutes} 分钟" else "未玩",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun CompactAction(
    text: String,
    enabled: Boolean = true,
    color: Color = MaterialTheme.colorScheme.primary,
    onClick: () -> Unit
) {
    TextButton(
        onClick = onClick,
        enabled = enabled,
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelLarge,
            color = if (enabled) color else MaterialTheme.colorScheme.outline
        )
    }
}

@Composable
private fun DeleteGroupDialog(group: String, count: Int, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val groups = com.gamescheck.app.data.Store.snapshot().groups
    val onlyOne = groups.size <= 1

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("删除分组「$group」", maxLines = 2, overflow = TextOverflow.Ellipsis)
        },
        text = {
            Column {
                if (onlyOne) {
                    Text(
                        "至少要保留一个分组，先把别的分组建好再删这个。",
                        style = MaterialTheme.typography.bodyMedium
                    )
                } else if (count == 0) {
                    Text(
                        "这个分组里没有游戏，删除后分组入口会消失。",
                        style = MaterialTheme.typography.bodyMedium
                    )
                } else {
                    Text(
                        "组内有 $count 款游戏，请选择历史记录怎么处理：",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(Modifier.padding(top = 6.dp))
                    DeleteOption(
                        title = "保留历史",
                        desc = "游戏转为「归档」：不再提醒、不计入完成率，历史与连续天数都保留",
                        danger = false
                    ) {
                        Tasks.deleteGroupKeepHistory(ctx, group)
                        Toast.makeText(ctx, "已删除分组，$count 款游戏已归档", Toast.LENGTH_SHORT).show()
                        onDismiss()
                    }
                    DeleteOption(
                        title = "彻底删除",
                        desc = "组内游戏和历史记录一并删除，无法恢复",
                        danger = true
                    ) {
                        Tasks.deleteGroupHard(ctx, group)
                        Toast.makeText(ctx, "已彻底删除分组和 $count 款游戏", Toast.LENGTH_SHORT).show()
                        onDismiss()
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (!onlyOne && count == 0) {
                    Tasks.deleteGroupHard(ctx, group)
                    Toast.makeText(ctx, "已删除分组", Toast.LENGTH_SHORT).show()
                }
                onDismiss()
            }) { Text(if (!onlyOne && count == 0) "删除分组" else "取消") }
        }
    )
}

@Composable
private fun DeleteOption(
    title: String,
    desc: String,
    danger: Boolean,
    onClick: () -> Unit
) {
    Column(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp)
    ) {
        Text(
            title,
            style = MaterialTheme.typography.bodyLarge,
            color = if (danger) Color(0xFFD9534F) else MaterialTheme.colorScheme.onSurface
        )
        Text(
            desc,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
