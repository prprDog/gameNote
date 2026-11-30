package com.gamescheck.app.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap

object AppIcons {
    private val cache = LruCache<String, Bitmap>(160)

    private val letterColors = intArrayOf(
        0xFF5B46E8.toInt(), 0xFF0DA271.toInt(), 0xFFE8590C.toInt(), 0xFF1C7ED6.toInt(),
        0xFFAE3EC9.toInt(), 0xFFD6336C.toInt(), 0xFF0CA678.toInt(), 0xFFF08C00.toInt()
    )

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

    /** 自定义条目的首字头像：底色由名字散列决定 */
    fun letterBitmap(label: String, sizePx: Int = 96): Bitmap {
        val key = "letter:$label@$sizePx"
        cache.get(key)?.let { return it }
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val idx = Math.floorMod(label.hashCode(), letterColors.size)
        paint.color = letterColors[idx]
        val r = sizePx * 0.22f
        canvas.drawRoundRect(0f, 0f, sizePx.toFloat(), sizePx.toFloat(), r, r, paint)
        paint.color = Color.WHITE
        paint.textAlign = Paint.Align.CENTER
        paint.typeface = Typeface.DEFAULT_BOLD
        paint.textSize = sizePx * 0.5f
        val fm = paint.fontMetrics
        val y = sizePx / 2f - (fm.ascent + fm.descent) / 2f
        canvas.drawText(initialOf(label), sizePx / 2f, y, paint)
        cache.put(key, bmp)
        return bmp
    }

    fun letterImage(label: String, sizePx: Int = 96): ImageBitmap =
        letterBitmap(label, sizePx).asImageBitmap()

    private fun initialOf(label: String): String {
        val t = label.trim()
        if (t.isEmpty()) return "?"
        val cp = t.codePointAt(0)
        return String(Character.toChars(cp))
    }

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
