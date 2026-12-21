package code.name.monkey.retromusic.glide

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.Drawable

internal class ArtistMonogram(name: String) : Drawable() {
    private val initial = name.firstOrNull { it.isLetterOrDigit() }?.uppercase() ?: "♪"
    private val index = (name.hashCode() and Int.MAX_VALUE) % colors.size
    private val ground = Paint().apply { color = colors[index] }
    private val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xff25223b.toInt()
        typeface = Typeface.create("sans-serif-black", Typeface.NORMAL)
        textAlign = Paint.Align.CENTER
    }

    override fun draw(canvas: Canvas) {
        val size = minOf(bounds.width(), bounds.height())
        val x = bounds.exactCenterX()
        val y = bounds.exactCenterY()
        canvas.drawRect(bounds, ground)
        ink.textSize = size * 0.52f
        canvas.drawText(initial, x, y - (ink.ascent() + ink.descent()) / 2, ink)
    }

    override fun setAlpha(alpha: Int) {
        ground.alpha = alpha
        ink.alpha = alpha
        invalidateSelf()
    }

    override fun setColorFilter(filter: ColorFilter?) {
        ground.colorFilter = filter
        ink.colorFilter = filter
        invalidateSelf()
    }

    @Deprecated("Required by Drawable")
    override fun getOpacity() = PixelFormat.TRANSLUCENT

    private companion object {
        val colors = intArrayOf(
            0xffffc476.toInt(), 0xfff8bce2.toInt(), 0xffaaf1c7.toInt(),
            0xffb1bcff.toInt(), 0xffff9f9f.toInt(), 0xff91c3ff.toInt()
        )
    }
}
