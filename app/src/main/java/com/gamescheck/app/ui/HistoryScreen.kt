package com.gamescheck.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Divider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.gamescheck.app.data.AppState
import com.gamescheck.app.data.TrackedApp
import com.gamescheck.app.util.DateUtils
import java.time.LocalDate

@Composable
fun HistoryScreen(state: AppState) {
    val today = LocalDate.now()
    val todayKey = DateUtils.todayKey()
    val days = (89 downTo 0).map { today.minusDays(it.toLong()) }
    val all = state.orderedForDisplay(includeArchived = true)
    val archived = all.filter { it.archived }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Text("最近 90 天", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(10.dp))
        Heatmap(state, days)
        Spacer(Modifier.height(24.dp))
        Text("连续打卡", style = MaterialTheme.typography.titleMedium)

        if (all.isEmpty()) {
            Spacer(Modifier.height(6.dp))
            Text(
                "还没有添加游戏",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        state.groups.forEach { group ->
            val list = all.filter { it.group == group && !it.archived }
            if (list.isEmpty()) return@forEach
            val (done, total) = state.groupProgress(todayKey, group)
            GroupStreakHeader(group, done, total)
            list.forEach { app -> StreakRow(app, state) }
        }

        if (archived.isNotEmpty()) {
            GroupStreakHeader("已归档", null, archived.size)
            archived.forEach { app -> StreakRow(app, state, showGroup = true) }
        }
    }
}

@Composable
private fun GroupStreakHeader(name: String, done: Int?, total: Int) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 18.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            name,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.width(8.dp))
        Text(
            if (done == null) "$total 款" else "$done/$total",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.weight(1f))
    }
}

@Composable
private fun Heatmap(state: AppState, days: List<LocalDate>) {
    if (days.isEmpty()) return
    // GitHub 式：7 行（周一→周日）× N 列（每周一列），格子按屏宽自适应撑满
    val leading = days.first().dayOfWeek.value - 1 // Monday = 0
    val cells: List<LocalDate?> = List(leading) { null } + days
    val weeks = cells.chunked(7)

    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        for (row in 0 until 7) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                weeks.forEach { week ->
                    val day = week.getOrNull(row)
                    Box(
                        Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(3.dp))
                            .background(dayColor(state, day))
                    )
                }
            }
        }
    }
    Spacer(Modifier.height(8.dp))
    Text(
        "浅 → 深 = 完成率",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun dayColor(state: AppState, day: LocalDate?): Color {
    if (day == null) return Color.Transparent
    val key = day.toString()
    val rec = state.records[key]
    val apps = state.apps.filter { !it.archived }
    val target = apps.count { rec?.stats?.get(it.pkg)?.skipped != true }
    val done = apps.count { app ->
        rec?.stats?.get(app.pkg)?.isDone(state.thresholdFor(app)) == true
    }
    val ratio = if (target == 0) 0f else done.toFloat() / target
    return when {
        ratio <= 0f -> MaterialTheme.colorScheme.surfaceVariant
        ratio >= 1f -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.22f + 0.6f * ratio)
    }
}

@Composable
private fun StreakRow(app: TrackedApp, state: AppState, showGroup: Boolean = false) {
    val threshold = state.thresholdFor(app)
    val streak = streakOf(state, app, threshold)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppIcon(app.pkg, 30.dp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                app.label,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1
            )
            if (showGroup) {
                Text(
                    app.group,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Text(
            if (streak > 0) "连续 $streak 天" else "未连续",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (streak >= 7) FontWeight.Bold else FontWeight.Normal,
            color = if (streak > 0) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.End
        )
    }
    Divider(color = MaterialTheme.colorScheme.surfaceVariant)
}

fun streakOf(state: AppState, app: TrackedApp, threshold: Int): Int {
    var day = LocalDate.now()
    val todayStat = state.records[day.toString()]?.stats?.get(app.pkg)
    if (todayStat == null || !todayStat.isDone(threshold)) {
        day = day.minusDays(1)
    }
    var count = 0
    while (count < 999) {
        val st = state.records[day.toString()]?.stats?.get(app.pkg) ?: break
        if (!st.isDone(threshold)) break
        count++
        day = day.minusDays(1)
    }
    return count
}
