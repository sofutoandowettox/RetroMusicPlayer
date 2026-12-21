package code.name.monkey.retromusic.views

import android.animation.ValueAnimator
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.os.Build
import android.util.AttributeSet
import androidx.core.graphics.withSave
import code.name.monkey.retromusic.helper.MusicPlayerRemote
import com.google.android.material.slider.Slider
import kotlin.math.PI
import kotlin.math.sin

/** Keep Material's thumb, hit testing, keyboard and accessibility handling. */
class PlaybackSlider(context: Context, attrs: AttributeSet) : Slider(context, attrs) {
    private val dp = resources.displayMetrics.density
    private val wave = Path()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeWidth = 4f * dp
    }
    var playing = false
        set(value) {
            field = value
            invalidate()
        }

    init {
        trackActiveTintList = ColorStateList.valueOf(Color.TRANSPARENT)
    }

    fun updatePlayback(progress: Int, total: Int) {
        playing = MusicPlayerRemote.isPlaying
        if (isPressed || total <= 0) return
        valueTo = total.toFloat()
        value = progress.coerceIn(0, total).toFloat()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val fraction = ((value - valueFrom) / (valueTo - valueFrom)).coerceIn(0f, 1f)
        val length = fraction * trackWidth - 8f * dp
        if (length <= 0f) return
        val animate = playing && !isPressed && isShown &&
            (Build.VERSION.SDK_INT < 26 || ValueAnimator.areAnimatorsEnabled())
        val phase = if (animate) drawingTime % 1600L / 1600.0 else 0.0
        val center = height / 2f
        val start = trackSidePadding.toFloat()
        paint.color = thumbTintList.getColorForState(drawableState, thumbTintList.defaultColor)
        wave.rewind()
        wave.moveTo(start, center)
        if (animate) {
            var x = 0f
            while (x < length) {
                val envelope = minOf(1f, x / (8 * dp), (length - x) / (8 * dp))
                val y = sin(2 * PI * (x / (24 * dp) - phase)).toFloat() * 4f * dp
                wave.lineTo(start + x, center + y * envelope)
                x += dp
            }
            postInvalidateDelayed(33L)
        }
        wave.lineTo(start + length, center)
        canvas.withSave {
            if (layoutDirection == LAYOUT_DIRECTION_RTL) canvas.scale(-1f, 1f, width / 2f, center)
            canvas.drawPath(wave, paint)
        }
    }
}
