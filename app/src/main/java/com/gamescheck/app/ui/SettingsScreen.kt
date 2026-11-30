package com.gamescheck.app.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Divider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.gamescheck.app.data.AppState
import com.gamescheck.app.data.Store
import com.gamescheck.app.notify.ReminderScheduler
import com.gamescheck.app.update.UpdateCache
import com.gamescheck.app.update.UpdateChecker
import com.gamescheck.app.update.UpdateUi
import com.gamescheck.app.util.Permissions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SettingsScreen(state: AppState, onAdd: () -> Unit, onManageGroups: () -> Unit) {
    val ctx = LocalContext.current
    val s = state.settings
    var windowOpen by remember { mutableStateOf(false) }
    var thresholdOpen by remember { mutableStateOf(false) }
    var intervalOpen by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    var checking by remember { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        GroupCard("提醒") {
            SwitchRow(
                title = "提醒开关",
                checked = s.notifyEnabled
            ) { on ->
                Store.update { it.settings.notifyEnabled = on }
                if (on) ReminderScheduler.schedule(ctx) else ReminderScheduler.cancel(ctx)
            }
            SettingRow("默认提醒时间", "${s.windowStart} – ${s.windowEnd}") { windowOpen = true }
            SettingRow("检查间隔", "每 ${s.intervalMinutes} 分钟检查一次") { intervalOpen = true }
            SettingRow("默认阈值", "${s.defaultThreshold} 分钟") { thresholdOpen = true }
            Text(
                "以上为默认值；单款游戏可在今日页长按 → 提醒与完成，单独设置时间段和阈值，或直接关闭提醒。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }

        GroupCard("游戏") {
            SettingRow("添加游戏", "自动扫描已安装应用") { onAdd() }
            SettingRow(
                "分组管理",
                state.groups.joinToString("、"),
                maxLines = 1
            ) { onManageGroups() }
            SettingRow("已添加", "${state.apps.size} 款，其中归档 ${state.apps.count { it.archived }} 款") { }
        }

        GroupCard("权限体检") {
            PermRow(
                "使用情况访问",
                Permissions.hasUsageAccess(ctx),
                "读取各游戏今日前台时长"
            ) { Permissions.openUsageAccess(ctx) }
            PermRow(
                "通知",
                Permissions.notificationsEnabled(ctx),
                "窗口内推送提醒"
            ) { Permissions.openNotificationSettings(ctx) }
            PermRow(
                "精确闹钟",
                Permissions.canScheduleExactAlarms(ctx),
                "20:00 准点提醒，关闭后可能延迟"
            ) { Permissions.openExactAlarm(ctx) }
            PermRow(
                "电池不优化",
                Permissions.ignoringBatteryOptimizations(ctx),
                "后台任务不被系统杀掉"
            ) { Permissions.openBattery(ctx) }
            PermRow(
                "自启动（各 ROM）",
                null,
                "小米/OPPO/vivo 需手动开启"
            ) { Permissions.openAutostart(ctx) }
        }

        GroupCard("数据") {
            SettingRow("导出数据", "复制 JSON 到剪贴板") {
                val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("gamescheck", Store.exportText()))
                Toast.makeText(ctx, "已复制到剪贴板", Toast.LENGTH_SHORT).show()
            }
            SettingRow("数据保留", "最近 90 天，仅存本机") { }
            SettingRow("清理更新缓存", "删除已下载的旧安装包") {
                val freed = UpdateCache.clearAll(ctx)
                Toast.makeText(ctx, "已释放 ${freed / 1024} KB", Toast.LENGTH_SHORT).show()
            }
        }

        GroupCard("关于") {
            SettingRow("当前版本", "v${UpdateChecker.currentVersion()}") { }
            SettingRow(
                "检查更新",
                if (checking) "检查中…" else "连接 GitHub Releases"
            ) {
                if (!checking) {
                    checking = true
                    scope.launch {
                        val info = withContext(Dispatchers.IO) { UpdateChecker.check(ctx, true) }
                        checking = false
                        if (info != null) {
                            UpdateUi.available.value = info
                        } else {
                            Toast.makeText(
                                ctx,
                                "已是最新版本 v${UpdateChecker.currentVersion()}",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                }
            }
        }

        Text(
            "玩了吗 v${UpdateChecker.currentVersion()} · 数据仅存本机",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(4.dp)
        )
    }

    if (windowOpen) TimeWindowDialog(onDismiss = { windowOpen = false })
    if (thresholdOpen) ThresholdDialog(
        initial = s.defaultThreshold,
        title = "默认打勾阈值",
        allowFollow = false,
        onDismiss = { thresholdOpen = false }
    ) { value ->
        Store.update { it.settings.defaultThreshold = value.coerceIn(1, 60) }
        thresholdOpen = false
    }
    if (intervalOpen) IntervalDialog(
        current = s.intervalMinutes,
        onDismiss = { intervalOpen = false }
    ) { value ->
        Store.update { it.settings.intervalMinutes = value }
        ReminderScheduler.schedule(ctx)
        intervalOpen = false
    }
}

@Composable
fun GroupCard(title: String, content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(Modifier.padding(vertical = 6.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
            content()
        }
    }
}

@Composable
fun SettingRow(
    title: String,
    value: String,
    maxLines: Int = 2,
    onClick: () -> Unit
) {
    Divider(color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.padding(horizontal = 16.dp))
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.width(12.dp))
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
            textAlign = androidx.compose.ui.text.style.TextAlign.End
        )
    }
}

@Composable
fun SwitchRow(title: String, checked: Boolean, onChecked: (Boolean) -> Unit) {
    Divider(color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.padding(horizontal = 16.dp))
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChecked)
    }
}

@Composable
private fun PermRow(
    title: String,
    ok: Boolean?,
    desc: String,
    onClick: () -> Unit
) {
    Divider(color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.padding(horizontal = 16.dp))
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                desc,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        val label = when (ok) {
            true -> "已开启"
            false -> "去开启"
            null -> "手动"
        }
        val color = when (ok) {
            true -> MaterialTheme.colorScheme.primary
            false -> Color(0xFFD9534F)
            null -> MaterialTheme.colorScheme.onSurfaceVariant
        }
        Text(label, style = MaterialTheme.typography.labelLarge, color = color)
    }
}
