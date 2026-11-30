package com.gamescheck.app.update

import android.content.Context
import java.io.File

/** 下载的安装包放在应用私有目录 update/，只保留当前版本，避免越滚越大 */
object UpdateCache {
    private const val DIR = "update"
    private const val DAY_MS = 24L * 60 * 60 * 1000

    fun dir(ctx: Context): File =
        File(ctx.filesDir, DIR).apply { mkdirs() }

    fun apkFile(ctx: Context, version: String): File = File(dir(ctx), "gamescheck-$version.apk")

    fun partFile(ctx: Context, version: String): File = File(dir(ctx), "gamescheck-$version.apk.part")

    fun clean(ctx: Context, currentVersion: String) {
        val downloading = UpdateRuntime.state.value.status == UpdateRuntime.DOWNLOADING
        val keepApk = apkFile(ctx, currentVersion).name
        val keepPart = partFile(ctx, currentVersion).name
        val now = System.currentTimeMillis()
        dir(ctx).listFiles()?.forEach { f ->
            if (f.isDirectory) return@forEach
            when {
                f.name == keepApk -> Unit
                f.name.endsWith(".part") -> {
                    if (downloading && f.name == keepPart) return@forEach
                    if (now - f.lastModified() > DAY_MS) f.delete()
                }

                f.name.endsWith(".apk") -> f.delete()
                else -> f.delete()
            }
        }
    }

    fun clearAll(ctx: Context): Long {
        var freed = 0L
        dir(ctx).listFiles()?.forEach { f ->
            val len = f.length()
            if (f.delete()) freed += len
        }
        return freed
    }
}
