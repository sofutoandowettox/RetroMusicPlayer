package code.name.monkey.retromusic.extensions

import android.graphics.Color
import android.view.View
import android.view.animation.PathInterpolator
import androidx.fragment.app.Fragment
import code.name.monkey.retromusic.R
import com.google.android.material.transition.MaterialArcMotion
import com.google.android.material.transition.MaterialContainerTransform

internal fun Fragment.coverMotion() = MaterialContainerTransform().apply {
    drawingViewId = R.id.fragment_container
    scrimColor = Color.TRANSPARENT
    duration = 420L
    setAllContainerColors(surfaceColor())
    setPathMotion(MaterialArcMotion())
    fadeMode = MaterialContainerTransform.FADE_MODE_CROSS
}

internal fun revealDetails(vararg elements: View) {
    if (android.os.Build.VERSION.SDK_INT >= 26 && !android.animation.ValueAnimator.areAnimatorsEnabled()) return
    elements.forEachIndexed { index, view ->
        view.alpha = 0f
        view.translationY = (12 + index * 6) * view.resources.displayMetrics.density
        view.animate().alpha(1f).translationY(0f).setStartDelay(60L + index * 48L)
            .setDuration(380L).setInterpolator(PathInterpolator(0.2f, 0.9f, 0.25f, 1.08f)).start()
    }
}

internal fun View.coverBackdrop(color: Int) {
    val base = context.surfaceColor()
    val tint = androidx.core.graphics.ColorUtils.blendARGB(base, color, 0.18f)
    background = android.graphics.drawable.GradientDrawable(
        android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
        intArrayOf(tint, base, base)
    )
}

internal fun View.followCover(cover: com.google.android.material.card.MaterialCardView) {
    val scroll = findViewById<View>(R.id.container) as? androidx.core.widget.NestedScrollView ?: return
    scroll.setOnScrollChangeListener(androidx.core.widget.NestedScrollView.OnScrollChangeListener { _, _, y, _, _ ->
        val fraction = (y.toFloat() / cover.height.coerceAtLeast(1)).coerceIn(0f, 1f)
        cover.translationY = y * 0.13f
        cover.scaleX = 1f - 0.12f * fraction
        cover.scaleY = cover.scaleX
        cover.alpha = 1f - fraction * 0.55f
    })
}
