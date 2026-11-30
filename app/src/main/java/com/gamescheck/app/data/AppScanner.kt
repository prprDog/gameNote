package com.gamescheck.app.data

import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager

data class InstalledApp(
    val pkg: String,
    val label: String,
    val isGame: Boolean
)

object AppScanner {
    private val gameHints = listOf("游戏", "game", "手游", "mihoyo", "tencent", "netease", "hoyoverse", "garena")

    fun scan(ctx: Context): List<InstalledApp> {
        val pm = ctx.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = try {
            pm.queryIntentActivities(intent, 0)
        } catch (t: Throwable) {
            emptyList()
        }
        val list = resolved.mapNotNull { ri ->
            val pkg = ri.activityInfo?.packageName ?: return@mapNotNull null
            if (pkg == ctx.packageName) return@mapNotNull null
            val ai = ri.activityInfo.applicationInfo ?: return@mapNotNull null
            val label = pm.getApplicationLabel(ai).toString()
            val gameCategory = if (android.os.Build.VERSION.SDK_INT >= 26) {
                ai.category == ApplicationInfo.CATEGORY_GAME
            } else {
                false
            }
            val hinted = gameHints.any {
                pkg.contains(it, true) || label.contains(it, true)
            }
            InstalledApp(pkg, label, gameCategory || hinted)
        }.distinctBy { it.pkg }
        return list.sortedWith(compareByDescending<InstalledApp> { it.isGame }.thenBy { it.label })
    }

    fun launchIntent(ctx: Context, pkg: String): Intent? = try {
        ctx.packageManager.getLaunchIntentForPackage(pkg)
    } catch (t: Throwable) {
        null
    }

    fun labelOf(ctx: Context, pkg: String): String? = try {
        val pm: PackageManager = ctx.packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
    } catch (t: Throwable) {
        null
    }

    fun isInstalled(ctx: Context, pkg: String): Boolean = try {
        ctx.packageManager.getApplicationInfo(pkg, 0)
        true
    } catch (t: PackageManager.NameNotFoundException) {
        false
    }
}
