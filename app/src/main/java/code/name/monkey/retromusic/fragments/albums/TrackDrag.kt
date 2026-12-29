package code.name.monkey.retromusic.fragments.albums

import android.graphics.Canvas
import android.graphics.Rect
import android.os.SystemClock
import androidx.core.view.ancestors
import androidx.core.widget.NestedScrollView
import android.view.MotionEvent
import android.view.View
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.RecyclerView
import code.name.monkey.retromusic.R
import code.name.monkey.retromusic.adapter.song.SongAdapter

internal fun RecyclerView.enableTrackDrag(
    tracks: SongAdapter, key: String, offset: Int = 0, onChanged: () -> Unit
) {
    val edge = DragScroll(this)
    val drag = ItemTouchHelper(object : ItemTouchHelper.SimpleCallback(
        ItemTouchHelper.UP or ItemTouchHelper.DOWN, 0
    ) {
        private var changed = false

        // RecyclerView may extend well past the visible viewport.
        override fun interpolateOutOfBoundsScroll(
            recyclerView: RecyclerView, viewSize: Int, viewSizeOutOfBounds: Int,
            totalSize: Int, msSinceStartScroll: Long
        ) = 0

        override fun onChildDraw(
            c: Canvas, list: RecyclerView, holder: RecyclerView.ViewHolder,
            dX: Float, dY: Float, actionState: Int, isCurrentlyActive: Boolean
        ) {
            super.onChildDraw(c, list, holder, dX, dY, actionState, isCurrentlyActive)
            if (isCurrentlyActive) edge.update(holder.itemView, dY)
        }
        override fun isLongPressDragEnabled() = false
        override fun onSwiped(holder: RecyclerView.ViewHolder, direction: Int) = Unit
        override fun onMove(list: RecyclerView, source: RecyclerView.ViewHolder, target: RecyclerView.ViewHolder): Boolean {
            val from = source.bindingAdapterPosition - offset
            val to = target.bindingAdapterPosition - offset
            if (from !in tracks.dataSet.indices || to !in tracks.dataSet.indices || from == to) return false
            tracks.dataSet.add(to, tracks.dataSet.removeAt(from))
            changed = true
            tracks.notifyItemMoved(from + offset, to + offset)
            return true
        }

        override fun onSelectedChanged(holder: RecyclerView.ViewHolder?, state: Int) {
            if (state == ItemTouchHelper.ACTION_STATE_IDLE) edge.stop()
            super.onSelectedChanged(holder, state)
            if (state == ItemTouchHelper.ACTION_STATE_IDLE && changed && tracks.dataSet.isNotEmpty()) {
                changed = false
                AlbumOrder.saveTracks(key, tracks.dataSet)
                onChanged()
            }
        }
    })
    drag.attachToRecyclerView(this)
    addOnChildAttachStateChangeListener(object : RecyclerView.OnChildAttachStateChangeListener {
        override fun onChildViewAttachedToWindow(view: View) {
            val handle = view.findViewById<View>(R.id.drag_view) ?: return
            handle.visibility = View.VISIBLE
            handle.layoutParams.width = (40 * resources.displayMetrics.density).toInt()
            handle.setOnTouchListener { _, event ->
                if (event.actionMasked == MotionEvent.ACTION_DOWN && tracks.actionMode == null) {
                    parent.requestDisallowInterceptTouchEvent(true)
                    edge.start(event, view)
                    drag.startDrag(getChildViewHolder(view))
                }
                true
            }
        }
        override fun onChildViewDetachedFromWindow(view: View) = Unit
    })
}

private class DragScroll(private val list: RecyclerView) : Runnable {
    private val bounds = Rect()
    private val location = IntArray(2)
    private val density = list.resources.displayMetrics.density
    private var outer: NestedScrollView? = null
    private var down = 0L
    private var x = 0f
    private var y = 0f
    private var grab = 0f
    private var moved = false
    private var scheduled = false
    private var miniPlayer: View? = null
    private val playerBounds = Rect()
    private var lastFrame = 0L

    fun start(event: MotionEvent, item: View) {
        miniPlayer = list.rootView.findViewById(R.id.miniPlayerFragment)
        moved = false
        lastFrame = 0L
        outer = list.ancestors.filterIsInstance<NestedScrollView>().firstOrNull()
        item.getLocationOnScreen(location)
        grab = event.rawY - location[1]
        down = event.downTime
        x = event.rawX
    }

    fun update(item: View, dy: Float) {
        if (!moved && kotlin.math.abs(dy) < 6 * density) return
        moved = true
        y = item.top + dy + grab
        if (!scheduled && down != 0L) {
            scheduled = true
            list.postOnAnimation(this)
        }
    }

    fun stop() {
        down = 0L
        list.removeCallbacks(this)
        scheduled = false
    }

    override fun run() {
        scheduled = false
        if (down == 0L || !list.isAttachedToWindow || !list.getLocalVisibleRect(bounds)) return
        val zone = minOf(80 * density, bounds.height() / 4f)
        var bottom = bounds.bottom
        if (miniPlayer?.getGlobalVisibleRect(playerBounds) == true) {
            list.getLocationInWindow(location)
            val playerTop = playerBounds.top - location[1]
            if (playerTop > bounds.top) bottom = minOf(bottom, playerTop)
        }
        val pressure = when {
            y < bounds.top + zone -> y - bounds.top - zone
            y > bottom - zone -> y - bottom + zone
            else -> return
        }
        val frame = SystemClock.uptimeMillis()
        val elapsed = (frame - lastFrame).coerceIn(1L, 24L)
        lastFrame = frame
        val step = (pressure / zone).coerceIn(-1f, 1f) * .85f * density * elapsed
        val host = outer ?: list
        if (!host.canScrollVertically(if (step > 0) 1 else -1)) return
        val before = host.scrollY
        host.scrollBy(0, step.toInt().let { if (it == 0) step.compareTo(0f) else it })
        // Re-evaluate the drop target even while the finger stays still.
        list.getLocationOnScreen(location)
        val move = MotionEvent.obtain(down, SystemClock.uptimeMillis(), MotionEvent.ACTION_MOVE,
            x - location[0], y + host.scrollY - before, 0)
        list.dispatchTouchEvent(move)
        move.recycle()
    }
}
