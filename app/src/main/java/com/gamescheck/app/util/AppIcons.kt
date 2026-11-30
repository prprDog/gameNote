package com.gamescheck.app.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap

object AppIcons {
    private val cache = LruCache<String, Bitmap>(160)

    fun bitmap(ctx: Context, pkg: String, sizePx: Int = 96): Bitmap? {
        val key = "$pkg@$sizePx"
        cache.get(key)?.let { return it }
        val bmp = try {
            val info = ctx.packageManager.getApplicationInfo(pkg, 0)
            val d = ctx.packageManager.getApplicationIcon(info)
            drawableToBitmap(d, sizePx)
        } catch (t: Throwable) {
            null
        } ?: return null
        cache.put(key, bmp)
        return bmp
    }

    fun image(ctx: Context, pkg: String, sizePx: Int = 96): ImageBitmap? =
        bitmap(ctx, pkg, sizePx)?.asImageBitmap()

    private fun drawableToBitmap(drawable: Drawable, size: Int): Bitmap? {
        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            val src = drawable.bitmap
            if (src.width >= size && src.height >= size) {
                return Bitmap.createScaledBitmap(src, size, size, true)
            }
        }
        val w = if (drawable.intrinsicWidth > 0) drawable.intrinsicWidth else size
        val h = if (drawable.intrinsicHeight > 0) drawable.intrinsicHeight else size
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, size, size)
        drawable.draw(canvas)
        if (w == 0 || h == 0) return null
        return bitmap
    }
}
