package com.gamescheck.app.update

import android.content.Context
import com.gamescheck.app.BuildConfig
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object UpdateChecker {
    private const val API = "https://api.github.com/repos/prprDog/gameNote/releases/latest"
    private const val PREFS = "update"
    private const val KEY_LAST_CHECK = "last_check"
    private const val DAY_MS = 24L * 60 * 60 * 1000

    fun currentVersion(): String = BuildConfig.VERSION_NAME

    /** 阻塞调用，请在 IO 线程执行；返回比当前版本新的 release，没有则 null */
    fun fetchLatest(): ReleaseInfo? {
        val conn = URL(API).openConnection() as HttpURLConnection
        return try {
            conn.connectTimeout = 10_000
            conn.readTimeout = 15_000
            conn.requestMethod = "GET"
            conn.setRequestProperty("Accept", "application/vnd.github+json")
            conn.setRequestProperty("User-Agent", "GamesCheck-Android")
            if (conn.responseCode != 200) {
                null
            } else {
                val text = conn.inputStream.bufferedReader().use { it.readText() }
                parse(text)
            }
        } catch (t: Throwable) {
            null
        } finally {
            runCatching { conn.disconnect() }
        }
    }

    internal fun parse(text: String): ReleaseInfo? {
        val root = JSONObject(text)
        val tag = root.optString("tag_name")
        if (tag.isBlank()) return null
        val notes = root.optString("body", "")
        val assets = root.optJSONArray("assets") ?: return null
        var apkUrl: String? = null
        var apkName: String? = null
        var apkSize = 0L
        var shaUrl: String? = null
        for (i in 0 until assets.length()) {
            val a = assets.optJSONObject(i) ?: continue
            val name = a.optString("name")
            when {
                name.endsWith(".apk", ignoreCase = true) -> {
                    apkUrl = a.optString("browser_download_url")
                    apkName = name
                    apkSize = a.optLong("size", 0L)
                }

                name.endsWith(".sha256", ignoreCase = true) -> {
                    shaUrl = a.optString("browser_download_url")
                }
            }
        }
        val url = apkUrl ?: return null
        return ReleaseInfo(
            version = Versions.normalize(tag),
            notes = notes,
            apkUrl = url,
            apkName = apkName ?: "gamescheck-${Versions.normalize(tag)}.apk",
            apkSize = apkSize,
            sha256Url = shaUrl
        )
    }

    /** 带节流的检查：非手动时 24 小时内只查一次 */
    fun check(ctx: Context, manual: Boolean): ReleaseInfo? {
        val prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        if (!manual) {
            val last = prefs.getLong(KEY_LAST_CHECK, 0L)
            if (now - last < DAY_MS) return null
        }
        val info = fetchLatest() ?: return null
        prefs.edit().putLong(KEY_LAST_CHECK, now).apply()
        return if (Versions.isNewer(info.version, currentVersion())) info else null
    }

    fun hasNewer(info: ReleaseInfo?): Boolean =
        info != null && Versions.isNewer(info.version, currentVersion())
}
