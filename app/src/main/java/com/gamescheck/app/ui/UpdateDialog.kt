package com.gamescheck.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.gamescheck.app.update.Installer
import com.gamescheck.app.update.ReleaseInfo
import com.gamescheck.app.update.UpdateChecker
import com.gamescheck.app.update.UpdateDownloadService
import com.gamescheck.app.update.UpdateRuntime
import java.io.File
import java.util.Locale

private fun mb(bytes: Long): String =
    String.format(Locale.US, "%.1f MB", bytes / 1048576.0)

@Composable
fun UpdateDialog(info: ReleaseInfo, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val state by UpdateRuntime.state.collectAsState()
    val downloading = state.status == UpdateRuntime.DOWNLOADING || state.status == UpdateRuntime.VERIFYING

    AlertDialog(
        onDismissRequest = { if (!downloading) onDismiss() },
        title = {
            Text(
                if (state.status == UpdateRuntime.DONE) "新版本已下载"
                else "发现新版本 v${info.version}"
            )
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                when (state.status) {
                    UpdateRuntime.DONE -> {
                        Text(
                            "安装包已下载完成，点「立即安装」覆盖升级，数据会保留。",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }

                    UpdateRuntime.DOWNLOADING, UpdateRuntime.VERIFYING -> {
                        Text(
                            if (state.status == UpdateRuntime.VERIFYING) "正在校验安装包…"
                            else "正在下载 ${state.progress}%",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = state.progress / 100f,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "${mb(state.received)} / ${mb(state.total)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "可以先关闭这个窗口，下载会在通知栏继续。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    UpdateRuntime.FAILED -> {
                        Text(
                            "下载失败：${state.error ?: "网络异常"}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    else -> {
                        Text(
                            "当前版本 v${UpdateChecker.currentVersion()} → v${info.version}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        if (info.apkSize > 0) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "安装包 ${mb(info.apkSize)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (info.notes.isNotBlank()) {
                            Spacer(Modifier.height(12.dp))
                            Text("更新说明", style = MaterialTheme.typography.labelLarge)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                info.notes.take(2000),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            when (state.status) {
                UpdateRuntime.DONE -> TextButton(onClick = {
                    onDismiss()
                    state.path?.let { p ->
                        Installer.install(ctx, File(p))
                    }
                }) { Text("立即安装") }

                UpdateRuntime.FAILED -> TextButton(onClick = {
                    UpdateRuntime.reset()
                    UpdateDownloadService.start(ctx, info)
                }) { Text("重试") }

                UpdateRuntime.DOWNLOADING, UpdateRuntime.VERIFYING -> TextButton(
                    onClick = { },
                    enabled = false
                ) { Text("下载中…") }

                else -> TextButton(onClick = {
                    UpdateDownloadService.start(ctx, info)
                }) { Text("下载更新") }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (downloading) "后台下载" else "以后再说")
            }
        }
    )
}
