package com.gamescheck.app.ui

import android.widget.Toast
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.gamescheck.app.data.AppScanner
import com.gamescheck.app.data.AppState
import com.gamescheck.app.data.REMINDER_CUSTOM
import com.gamescheck.app.data.REMINDER_OFF
import com.gamescheck.app.data.Tasks
import com.gamescheck.app.data.TrackedApp
import com.gamescheck.app.util.AppIcons
import com.gamescheck.app.util.DateUtils
import com.gamescheck.app.util.Permissions
import kotlinx.coroutines.launch
import java.time.LocalTime
import kotlin.math.roundToInt

private val ACTION_WIDTH = 168.dp

@Composable
fun TodayScreen(
    state: AppState,
    onLongPress: (TrackedApp) -> Unit,
    onLongPressGroup: (String) -> Unit,
    onAdd: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val today = DateUtils.todayKey()
    val ctx = LocalContext.current
    val ordered = state.orderedForDisplay()
    val done = state.doneCount(today)
    val target = state.targetCount(today)
    val pinned = ordered.filter { it.pinned }
    val rest = ordered.filter { !it.pinned }
    var openPkg by remember { mutableStateOf<String?>(null) }
    var removeTarget by remember { mutableStateOf<TrackedApp?>(null) }
    var reminderTarget by remember { mutableStateOf<TrackedApp?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 96.dp)
    ) {
        item { SummaryCard(state, done, target) }
        item { PermissionWarnings(onOpenSettings) }

        if (ordered.isEmpty()) {
            item { EmptyCard(onAdd) }
        }

        if (pinned.isNotEmpty()) {
            item { SectionHeader("置顶") }
            items(pinned, key = { "pin_" + it.pkg }) { app ->
                AppRow(
                    app = app,
                    state = state,
                    today = today,
                    showGroup = true,
                    open = openPkg == app.pkg,
                    onOpenChange = { open -> openPkg = if (open) app.pkg else null },
                    onRemove = { removeTarget = app },
                    onEditReminder = { reminderTarget = app },
                    onLongPress = { onLongPress(app) }
                )
            }
        }

        state.groups.forEach { group ->
            val list = rest.filter { it.group == group }
            if (list.isEmpty()) return@forEach
            val (gDone, gTotal) = state.groupProgress(today, group)
            val collapsed = state.isCollapsed(group)
            item(key = "sec_$group") {
                GroupHeader(
                    name = group,
                    done = gDone,
                    total = gTotal,
                    collapsed = collapsed,
                    onToggle = { Tasks.toggleGroupCollapsed(ctx, group) },
                    onLongPress = { onLongPressGroup(group) }
                )
            }
            if (!collapsed) {
                items(list, key = { it.pkg }) { app ->
                    AppRow(
                        app = app,
                        state = state,
                        today = today,
                        open = openPkg == app.pkg,
                        onOpenChange = { open -> openPkg = if (open) app.pkg else null },
                        onRemove = { removeTarget = app },
                        onEditReminder = { reminderTarget = app },
                        onLongPress = { onLongPress(app) }
                    )
                }
            }
        }

        val knownGroups = state.groups.toSet()
        val orphans = rest.filter { !knownGroups.contains(it.group) }
        if (orphans.isNotEmpty()) {
            item { SectionHeader("未分组") }
            items(orphans, key = { it.pkg }) { app ->
                AppRow(
                    app = app,
                    state = state,
                    today = today,
                    showGroup = true,
                    open = openPkg == app.pkg,
                    onOpenChange = { open -> openPkg = if (open) app.pkg else null },
                    onRemove = { removeTarget = app },
                    onEditReminder = { reminderTarget = app },
                    onLongPress = { onLongPress(app) }
                )
            }
        }
    }

    removeTarget?.let { app ->
        RemoveAppDialog(app = app, onDismiss = { removeTarget = null })
    }

    reminderTarget?.let { app ->
        ReminderSettingsDialog(
            app = app,
            onDismiss = { reminderTarget = null },
            onSaved = { reminderTarget = null }
        )
    }
}

@Composable
private fun GroupHeader(
    name: String,
    done: Int,
    total: Int,
    collapsed: Boolean,
    onToggle: () -> Unit,
    onLongPress: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onToggle, onLongClick = onLongPress)
            .padding(start = 20.dp, end = 16.dp, top = 16.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            name,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.width(6.dp))
        Text(
            "$done/$total",
            style = MaterialTheme.typography.labelMedium,
            color = if (total > 0 && done >= total) doneColor()
            else MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.weight(1f))
        Icon(
            if (collapsed) Icons.Default.KeyboardArrowDown else Icons.Default.KeyboardArrowUp,
            contentDescription = if (collapsed) "展开" else "折叠",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun SummaryCard(state: AppState, done: Int, target: Int) {
    val ctx = LocalContext.current
    val ratio = if (target > 0) done.toFloat() / target else 0f
    val s = state.settings
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp, 12.dp, 16.dp, 4.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    DateUtils.displayToday(),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { Tasks.refreshAll(ctx) }) { Text("刷新") }
            }
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    "$done",
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    " / $target 已完成",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
            }
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = ratio.coerceIn(0f, 1f),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.Notifications,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    "默认 ${s.windowStart}–${s.windowEnd} · 每 ${s.intervalMinutes} 分钟检查",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun PermissionWarnings(onOpenSettings: () -> Unit) {
    val ctx = LocalContext.current
    val missing = ArrayList<String>()
    if (!Permissions.hasUsageAccess(ctx)) missing.add("使用情况访问")
    if (!Permissions.canScheduleExactAlarms(ctx)) missing.add("精确闹钟")
    if (!Permissions.ignoringBatteryOptimizations(ctx)) missing.add("电池不优化")
    if (!Permissions.notificationsEnabled(ctx)) missing.add("通知")
    if (missing.isEmpty()) return

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp, 6.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)
    ) {
        Column(Modifier.padding(12.dp)) {
            Text(
                "缺少权限：" + missing.joinToString("、"),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onTertiaryContainer
            )
            Row {
                if (!Permissions.hasUsageAccess(ctx)) {
                    TextButton(onClick = { Permissions.openUsageAccess(ctx) }) {
                        Text("开启使用情况访问")
                    }
                }
                TextButton(onClick = onOpenSettings) { Text("去体检") }
            }
        }
    }
}

@Composable
private fun EmptyCard(onAdd: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp, 8.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            Modifier
                .padding(20.dp)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                "还没有添加游戏",
                style = MaterialTheme.typography.titleMedium,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "添加你每天想登录的游戏，超过阈值自动打勾",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = onAdd) {
                Text(
                    "添加游戏",
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        title,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 20.dp, top = 16.dp, bottom = 4.dp)
    )
}

@Composable
private fun SwipeRow(
    open: Boolean,
    onOpenChange: (Boolean) -> Unit,
    actions: @Composable RowScope.() -> Unit,
    content: @Composable () -> Unit
) {
    val density = LocalDensity.current
    val actionPx = with(density) { ACTION_WIDTH.toPx() }
    val offset = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(open) {
        offset.animateTo(if (open) -actionPx else 0f)
    }

    Box(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .matchParentSize()
                .padding(end = 4.dp),
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
            content = actions
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .shiftX(offset.value)
                .draggable(
                    state = rememberDraggableState { delta ->
                        scope.launch {
                            offset.snapTo((offset.value + delta).coerceIn(-actionPx, 0f))
                        }
                    },
                    orientation = Orientation.Horizontal,
                    onDragStopped = {
                        val target = if (offset.value < -actionPx / 2f) -actionPx else 0f
                        scope.launch { offset.animateTo(target) }
                        onOpenChange(target != 0f)
                    }
                )
                .background(MaterialTheme.colorScheme.background)
        ) {
            content()
        }
    }
}

private fun Modifier.shiftX(value: Float): Modifier =
    this.then(
        Modifier.offset { IntOffset(value.roundToInt(), 0) }
    )

@Composable
private fun SwipeAction(
    text: String,
    background: Color,
    textColor: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .width(80.dp)
            .height(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(background)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = textColor, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun AppRow(
    app: TrackedApp,
    state: AppState,
    today: String,
    showGroup: Boolean = false,
    open: Boolean,
    onOpenChange: (Boolean) -> Unit,
    onRemove: () -> Unit,
    onEditReminder: () -> Unit,
    onLongPress: () -> Unit
) {
    val ctx = LocalContext.current
    val st = state.statOf(today, app.pkg)
    val threshold = state.thresholdFor(app)
    val done = st.isDone(threshold)

    Box(Modifier.fillMaxWidth()) {
        SwipeRow(
            open = open,
            onOpenChange = onOpenChange,
            actions = {
                SwipeAction(
                    text = if (done) "取消完成" else "标记完成",
                    background = MaterialTheme.colorScheme.primary,
                    textColor = MaterialTheme.colorScheme.onPrimary
                ) {
                    Tasks.toggleManualDone(ctx, app.pkg)
                    onOpenChange(false)
                }
                Spacer(Modifier.width(4.dp))
                SwipeAction(
                    text = "移除",
                    background = Color(0xFFD9534F),
                    textColor = Color.White
                ) {
                    onOpenChange(false)
                    onRemove()
                }
            }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .combinedClickable(
                        onClick = {
                            if (open) {
                                onOpenChange(false)
                            } else if (app.custom) {
                                Toast.makeText(
                                    ctx,
                                    "自定义应用无法直接启动，左滑或长按可标记完成",
                                    Toast.LENGTH_SHORT
                                ).show()
                            } else if (AppScanner.isInstalled(ctx, app.pkg)) {
                                Tasks.launch(ctx, app.pkg)
                            }
                        },
                        onLongClick = onLongPress
                    )
                    .background(MaterialTheme.colorScheme.background)
                    .padding(horizontal = 16.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppIcon(app.pkg, 42.dp, if (done) 0.45f else 1f, label = app.label, custom = app.custom)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            app.label,
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (done) MaterialTheme.colorScheme.onSurfaceVariant
                            else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (showGroup) {
                            Spacer(Modifier.width(6.dp))
                            Text(
                                app.group,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .padding(horizontal = 6.dp, vertical = 1.dp)
                            )
                        }
                        if (!done && !st.skipped &&
                            state.isInReminderWindow(app, LocalTime.now())
                        ) {
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "该玩了",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimary,
                                maxLines = 1,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(MaterialTheme.colorScheme.primary)
                                    .padding(horizontal = 6.dp, vertical = 1.dp)
                            )
                        }
                    }
                    val sub = when {
                        app.custom -> "手动勾选完成"
                        st.minutes > 0 -> "${st.minutes} 分钟 · 阈值 $threshold′"
                        else -> "今天还没打开 · 阈值 $threshold′"
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            sub,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(6.dp))
                        ReminderChip(app = app, state = state, onClick = onEditReminder)
                    }
                }
                Spacer(Modifier.width(8.dp))
                when {
                    done -> Box(
                        Modifier
                            .size(22.dp)
                            .background(doneColor(), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.Check,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(15.dp)
                        )
                    }

                    st.skipped -> Text(
                        "已跳过",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    else -> Box(
                        Modifier
                            .size(22.dp)
                            .border(2.dp, MaterialTheme.colorScheme.outline, CircleShape)
                    )
                }
            }
        }
    }
}

@Composable
private fun ReminderChip(app: TrackedApp, state: AppState, onClick: () -> Unit) {
    val off = app.reminderMode == REMINDER_OFF
    val custom = app.reminderMode == REMINDER_CUSTOM
    val background = when {
        off -> MaterialTheme.colorScheme.surfaceVariant
        custom -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val foreground = when {
        off -> MaterialTheme.colorScheme.outline
        custom -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Row(
        modifier = Modifier
            .widthIn(max = 108.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(background)
            .clickable(onClick = onClick)
            .padding(horizontal = 7.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            Icons.Default.Notifications,
            contentDescription = "提醒时间",
            tint = foreground,
            modifier = Modifier.size(12.dp)
        )
        Spacer(Modifier.width(3.dp))
        Text(
            state.reminderChipLabel(app),
            style = MaterialTheme.typography.labelSmall,
            color = foreground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun AppIcon(pkg: String, size: Dp, alpha: Float = 1f, label: String? = null, custom: Boolean = false) {
    val ctx = LocalContext.current
    val bmp: ImageBitmap? = remember(pkg, label, custom) {
        if (custom) AppIcons.letterImage(label ?: pkg) else AppIcons.image(ctx, pkg)
    }
    if (bmp != null) {
        Image(
            bitmap = bmp,
            contentDescription = null,
            modifier = Modifier.size(size).alpha(alpha),
            contentScale = ContentScale.Fit
        )
    } else {
        Box(
            Modifier
                .size(size)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        )
    }
}
