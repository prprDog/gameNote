package com.gamescheck.app.notify

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.gamescheck.app.R
import com.gamescheck.app.data.AppScanner
import com.gamescheck.app.data.TrackedApp
import com.gamescheck.app.ui.MainActivity
import com.gamescheck.app.util.AppIcons
import com.gamescheck.app.util.Permissions

object Notifier {
    const val CHANNEL = "reminder"
    const val ID = 4101

    const val ACTION_SKIP = "com.gamescheck.app.ACTION_SKIP"
    const val ACTION_OPEN = "com.gamescheck.app.ACTION_OPEN"

    fun ensureChannel(ctx: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = ctx.getSystemService(NotificationManager::class.java)
            if (nm.getNotificationChannel(CHANNEL) == null) {
                val ch = NotificationChannel(CHANNEL, "打卡提醒", NotificationManager.IMPORTANCE_DEFAULT)
                ch.description = "提醒今天还没登录的游戏"
                ch.setShowBadge(true)
                nm.createNotificationChannel(ch)
            }
        }
    }

    /** 展示合并提醒；返回是否真的发出（权限被拒时返回 false） */
    fun showPending(ctx: Context, pending: List<TrackedApp>): Boolean {
        if (pending.isEmpty()) {
            cancel(ctx)
            return false
        }
        if (!Permissions.notificationsEnabled(ctx)) return false
        ensureChannel(ctx)

        val first = pending.first()
        val names = pending.take(3).joinToString("、") { it.label }
        val extra = if (pending.size > 3) " 等 ${pending.size} 款" else ""
        val body = "$names$extra"

        val listIntent = Intent(ctx, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val contentPi = PendingIntent.getActivity(
            ctx, 11, listIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val openPi = openPending(ctx, first.pkg)
        val skipPi = skipPending(ctx, first.pkg)

        val builder = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_notify)
            .setContentTitle("今天还有 ${pending.size} 款没打卡")
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(contentPi)
            .setAutoCancel(true)
            .setOnlyAlertOnce(false)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)

        AppIcons.bitmap(ctx, first.pkg, 128)?.let { builder.setLargeIcon(it) }

        if (openPi != null) builder.addAction(0, "打开 ${first.label}", openPi)
        if (skipPi != null) builder.addAction(0, "跳过 ${first.label}", skipPi)
        builder.addAction(0, "清单", contentPi)

        try {
            NotificationManagerCompat.from(ctx).notify(ID, builder.build())
            return true
        } catch (t: Throwable) {
            // 权限被撤销时静默失败
            return false
        }
    }

    private fun openPending(ctx: Context, pkg: String): PendingIntent? {
        val i = AppScanner.launchIntent(ctx, pkg) ?: return null
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return PendingIntent.getActivity(
            ctx, 12, i,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun skipPending(ctx: Context, pkg: String): PendingIntent {
        val i = Intent(ctx, NotificationActionReceiver::class.java)
            .setAction(ACTION_SKIP)
            .putExtra("pkg", pkg)
        return PendingIntent.getBroadcast(
            ctx, 13, i,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun cancel(ctx: Context) {
        runCatching { NotificationManagerCompat.from(ctx).cancel(ID) }
    }
}
