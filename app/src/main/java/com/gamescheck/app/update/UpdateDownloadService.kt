package com.gamescheck.app.update

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.gamescheck.app.R
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.Locale

/**
 * 应用内更新的下载服务。
 * - 前台服务 + 常驻通知，锁屏/切页面都不会被系统随手杀掉
 * - 支持断点续传（.part 文件 + Range 头）
 * - 下载完校验 SHA256，再重命名成正式 apk
 * - 完成后只发通知，点通知才进安装器（不打断用户当前操作）
 */
class UpdateDownloadService : Service() {

    companion object {
        const val ACTION_START = "com.gamescheck.app.update.START"
        const val EXTRA_VERSION = "version"
        const val EXTRA_URL = "url"
        const val EXTRA_SHA_URL = "sha_url"
        const val CHANNEL = "update"
        const val PROGRESS_ID = 7100
        const val DONE_ID = 7101
        const val EXTRA_PATH = "path"

        fun start(ctx: Context, info: ReleaseInfo) {
            val i = Intent(ctx, UpdateDownloadService::class.java)
                .setAction(ACTION_START)
                .putExtra(EXTRA_VERSION, info.version)
                .putExtra(EXTRA_URL, info.apkUrl)
                .putExtra(EXTRA_SHA_URL, info.sha256Url)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                ctx.startForegroundService(i)
            } else {
                ctx.startService(i)
            }
        }
    }

    private var worker: Thread? = null
    @Volatile
    private var stopped = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val version = intent?.getStringExtra(EXTRA_VERSION) ?: return START_NOT_STICKY
        val url = intent.getStringExtra(EXTRA_URL) ?: return START_NOT_STICKY
        val shaUrl = intent.getStringExtra(EXTRA_SHA_URL)
        val notif = progressNotification(0, "准备下载", 0, 0)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(PROGRESS_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(PROGRESS_ID, notif)
        }
        if (worker != null) return START_NOT_STICKY
        worker = Thread({ download(version, url, shaUrl) }, "gamescheck-update").also { it.start() }
        return START_NOT_STICKY
    }

    private fun download(version: String, url: String, shaUrl: String?) {
        UpdateRuntime.publish(UpdateRuntime.State(status = UpdateRuntime.DOWNLOADING, version = version))
        val part = UpdateCache.partFile(this, version)
        val target = UpdateCache.apkFile(this, version)
        var conn: HttpURLConnection? = null
        try {
            if (target.exists()) target.delete()
            var existing = if (part.exists()) part.length() else 0L
            conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 30_000
                setRequestProperty("User-Agent", "GamesCheck-Android")
                if (existing > 0) setRequestProperty("Range", "bytes=$existing-")
            }
            val code = conn.responseCode
            val resuming = existing > 0 && code == HttpURLConnection.HTTP_PARTIAL
            if (!resuming) existing = 0L
            val total = if (resuming) existing + conn.contentLength else conn.contentLength.toLong()
            var received = existing
            var lastNotify = 0L

            conn.inputStream.use { input ->
                FileOutputStream(part, resuming).use { out ->
                    val buf = ByteArray(64 * 1024)
                    while (!stopped) {
                        val n = input.read(buf)
                        if (n <= 0) break
                        out.write(buf, 0, n)
                        received += n
                        val pct = if (total > 0) (received * 100 / total).toInt() else 0
                        if (System.currentTimeMillis() - lastNotify > 400L) {
                            lastNotify = System.currentTimeMillis()
                            UpdateRuntime.publish(
                                UpdateRuntime.State(
                                    status = UpdateRuntime.DOWNLOADING,
                                    progress = pct,
                                    received = received,
                                    total = total,
                                    version = version
                                )
                            )
                            notifyProgress(pct, "下载中", received, total)
                        }
                    }
                }
            }
            if (stopped) {
                return
            }

            UpdateRuntime.publish(
                UpdateRuntime.State(
                    status = UpdateRuntime.VERIFYING,
                    progress = 100,
                    received = received,
                    total = total,
                    version = version
                )
            )
            notifyProgress(100, "校验安装包", received, total)

            if (!shaUrl.isNullOrBlank()) {
                val expected = fetchExpectedSha(shaUrl)
                if (expected != null) {
                    val actual = sha256(part)
                    if (!expected.equals(actual, ignoreCase = true)) {
                        part.delete()
                        fail("安装包校验失败，请重试")
                        return
                    }
                }
            }

            if (!part.renameTo(target)) {
                part.copyTo(target, overwrite = true)
                part.delete()
            }

            UpdateRuntime.publish(
                UpdateRuntime.State(
                    status = UpdateRuntime.DONE,
                    progress = 100,
                    version = version,
                    path = target.absolutePath
                )
            )
            stopForeground(STOP_FOREGROUND_REMOVE)
            notifyDone(target)
        } catch (t: Throwable) {
            if (!stopped) fail(t.message ?: "下载失败")
        } finally {
            runCatching { conn?.disconnect() }
            worker = null
            stopSelf()
        }
    }

    private fun fail(message: String) {
        UpdateRuntime.publish(
            UpdateRuntime.State(
                status = UpdateRuntime.FAILED,
                version = UpdateRuntime.state.value.version,
                error = message
            )
        )
        stopForeground(STOP_FOREGROUND_REMOVE)
        val nm = getSystemService(NotificationManager::class.java)
        nm.notify(
            DONE_ID,
            NotificationCompat.Builder(this, CHANNEL)
                .setSmallIcon(R.drawable.ic_notify)
                .setContentTitle("更新下载失败")
                .setContentText(message)
                .setAutoCancel(true)
                .build()
        )
    }

    private fun fetchExpectedSha(shaUrl: String): String? {
        return try {
            val c = (URL(shaUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000
                readTimeout = 10_000
                setRequestProperty("User-Agent", "GamesCheck-Android")
            }
            val text = c.inputStream.bufferedReader().use { it.readText() }
            c.disconnect()
            text.trim().split(Regex("\\s+")).firstOrNull()?.takeIf { it.length >= 64 }
        } catch (t: Throwable) {
            null
        }
    }

    private fun sha256(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(64 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n <= 0) break
                md.update(buf, 0, n)
            }
        }
        return md.digest().joinToString("") { String.format(Locale.US, "%02x", it) }
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            if (nm.getNotificationChannel(CHANNEL) == null) {
                val ch = NotificationChannel(CHANNEL, "应用更新", NotificationManager.IMPORTANCE_LOW)
                ch.description = "下载新版本安装包"
                ch.setShowBadge(false)
                nm.createNotificationChannel(ch)
            }
        }
    }

    private fun notifyProgress(pct: Int, text: String, received: Long, total: Long) {
        val nm = getSystemService(NotificationManager::class.java)
        nm.notify(PROGRESS_ID, progressNotification(pct, text, received, total))
    }

    private fun progressNotification(pct: Int, text: String, received: Long, total: Long): android.app.Notification {
        val size = if (total > 0) {
            String.format(Locale.US, "%.1f / %.1f MB", received / 1048576.0, total / 1048576.0)
        } else {
            String.format(Locale.US, "%.1f MB", received / 1048576.0)
        }
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_notify)
            .setContentTitle("正在下载新版本")
            .setContentText("$text · $size")
            .setProgress(100, pct, total <= 0)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()
    }

    private fun notifyDone(file: File) {
        val i = Intent(this, UpdateInstallReceiver::class.java)
            .putExtra(EXTRA_PATH, file.absolutePath)
        val pi = PendingIntent.getBroadcast(
            this, 7201, i,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val nm = getSystemService(NotificationManager::class.java)
        nm.notify(
            DONE_ID,
            NotificationCompat.Builder(this, CHANNEL)
                .setSmallIcon(R.drawable.ic_notify)
                .setContentTitle("新版本已下载完成")
                .setContentText("点击安装（同签名覆盖升级）")
                .setContentIntent(pi)
                .setAutoCancel(true)
                .build()
        )
    }

    override fun onDestroy() {
        stopped = true
        super.onDestroy()
    }
}
