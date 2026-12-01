package com.gamescheck.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.gamescheck.app.util.DateUtils
import java.time.LocalTime
import java.util.Locale

/**
 * 只读的时间字段：点一下弹出时钟选择，避免手输出现非法字符。
 */
@Composable
fun TimePickerField(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    onValueChange: (String) -> Unit
) {
    var showPicker by remember { mutableStateOf(false) }

    OutlinedButton(
        onClick = { showPicker = true },
        modifier = modifier,
        shape = RoundedCornerShape(8.dp)
    ) {
        Column(Modifier.fillMaxWidth()) {
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(value, style = MaterialTheme.typography.titleSmall)
        }
    }

    if (showPicker) {
        TimePickSheet(
            title = label,
            initial = value,
            onDismiss = { showPicker = false },
            onConfirm = { picked ->
                onValueChange(picked)
                showPicker = false
            }
        )
    }
}

@Composable
fun TimePickSheet(
    title: String,
    initial: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    val parsed = DateUtils.parseTime(initial) ?: LocalTime.of(20, 0)
    var hour by remember { mutableStateOf(parsed.hour) }
    var minute by remember { mutableStateOf(parsed.minute) }
    val sheetState = rememberModalBottomSheetState()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 4.dp)
        ) {
            Text(
                "$title  ${String.format(Locale.US, "%02d:%02d", hour, minute)}",
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(Modifier.height(2.dp))
            Text(
                "左右滑动选择，点数字即选中",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(12.dp))
            Text(
                "时",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            LazyRow(
                state = rememberLazyListState(initialFirstVisibleItemIndex = (hour - 2).coerceAtLeast(0)),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(24) { h ->
                    TimeChip(
                        text = String.format(Locale.US, "%02d", h),
                        selected = h == hour
                    ) { hour = h }
                }
            }

            Spacer(Modifier.height(10.dp))
            Text(
                "分",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            LazyRow(
                state = rememberLazyListState(initialFirstVisibleItemIndex = (minute - 3).coerceAtLeast(0)),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(60) { m ->
                    TimeChip(
                        text = String.format(Locale.US, "%02d", m),
                        selected = m == minute
                    ) { minute = m }
                }
            }

            Spacer(Modifier.height(8.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) { Text("取消") }
                TextButton(onClick = {
                    onConfirm(DateUtils.formatTime(LocalTime.of(hour, minute)))
                }) { Text("确定") }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun TimeChip(text: String, selected: Boolean, onClick: () -> Unit) {
    val bg = if (selected) MaterialTheme.colorScheme.primary
    else MaterialTheme.colorScheme.surfaceVariant
    val fg = if (selected) MaterialTheme.colorScheme.onPrimary
    else MaterialTheme.colorScheme.onSurfaceVariant
    Box(
        modifier = Modifier
            .size(width = 44.dp, height = 40.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(text, style = MaterialTheme.typography.titleSmall, color = fg)
    }
}
