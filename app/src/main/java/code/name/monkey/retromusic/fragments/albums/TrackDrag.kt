package code.name.monkey.retromusic.fragments.albums

import android.view.MotionEvent
import android.view.View
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.RecyclerView
import code.name.monkey.retromusic.R
import code.name.monkey.retromusic.adapter.song.SongAdapter

internal fun RecyclerView.enableTrackDrag(
    tracks: SongAdapter, key: String, offset: Int = 0, onChanged: () -> Unit
) {
    val drag = ItemTouchHelper(object : ItemTouchHelper.SimpleCallback(
        ItemTouchHelper.UP or ItemTouchHelper.DOWN, 0
    ) {
        private var changed = false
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
                    drag.startDrag(getChildViewHolder(view))
                }
                true
            }
        }
        override fun onChildViewDetachedFromWindow(view: View) = Unit
    })
}
