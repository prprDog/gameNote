package com.gamescheck.app.ui

import android.app.TimePickerDialog
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.gamescheck.app.util.DateUtils
import java.time.LocalTime
import java.util.Locale

/**
 * 只读的时间字段：点一下弹出系统时间选择器（时钟/滚盘由系统主题决定），
 * 不提供键盘输入，避免出现非法字符。
 */
@Composable
fun TimePickerField(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    onValueChange: (String) -> Unit
) {
    val ctx = LocalContext.current

    OutlinedButton(
        onClick = {
            val t = DateUtils.parseTime(value) ?: LocalTime.of(20, 0)
            TimePickerDialog(
                ctx,
                { _, hour, minute ->
                    onValueChange(String.format(Locale.US, "%02d:%02d", hour, minute))
                },
                t.hour,
                t.minute,
                true
            ).apply {
                setTitle(label)
            }.show()
        },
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
}
