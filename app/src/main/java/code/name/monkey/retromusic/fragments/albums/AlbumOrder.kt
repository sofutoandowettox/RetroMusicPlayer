package code.name.monkey.retromusic.fragments.albums

import android.view.Menu
import android.view.MenuItem
import code.name.monkey.retromusic.App
import code.name.monkey.retromusic.R
import code.name.monkey.retromusic.model.Album
import code.name.monkey.retromusic.model.Song
import code.name.monkey.retromusic.db.PlaylistWithSongs
import org.json.JSONArray
import java.text.Collator

internal enum class AlbumOrder(val label: Int) {
    MANUAL(R.string.manual_order),
    LIBRARY(R.string.library_order),
    TITLE(R.string.title_up), REVERSE(R.string.title_down),
    NEW(R.string.added_new), OLD(R.string.added_old),
    MODIFIED(R.string.modified_new), UNCHANGED(R.string.modified_old),
    MOST(R.string.count_high), FEWEST(R.string.count_low),
    LONG(R.string.length_high), SHORT(R.string.length_low),
    ARTIST(R.string.sort_order_artist), YEAR(R.string.sort_order_year);

    fun populate(menu: Menu, tracks: Boolean = false, folders: Boolean = false) {
        menu.clear()
        for (order in entries) {
            if (order == LIBRARY && !tracks) continue
            if (tracks && order in listOf(MOST, FEWEST)) continue
            if (folders && order in listOf(ARTIST, YEAR)) continue
            menu.add(R.id.album_order_group, order.label, Menu.NONE, order.label).isChecked = order == this
        }
        menu.setGroupCheckable(R.id.album_order_group, true, true)
    }

    fun albums(data: List<Album>, folders: Boolean): List<Album> {
        val collator = Collator.getInstance()
        val byTitle = data.sortedWith { a, b -> collator.compare(a.title, b.title) }
        if (this == MANUAL) {
            val saved = JSONArray(prefs.getString("positions_$folders", "[]"))
            val ranks = (0 until saved.length()).associateBy { saved.getString(it) }
            return byTitle.sortedBy { ranks[it.key()] ?: Int.MAX_VALUE }
        }
        if (this == REVERSE) return byTitle.asReversed()
        if (this == ARTIST) return byTitle.sortedWith { a, b ->
            collator.compare(a.albumArtist ?: a.artistName, b.albumArtist ?: b.artistName)
        }
        if (this == TITLE) return byTitle
        // Compute aggregate dates and durations once per album, outside the comparator.
        return byTitle.map { album ->
            val value = when (this) {
                NEW, OLD -> album.songs.maxOfOrNull { it.dateAdded } ?: 0L
                MODIFIED, UNCHANGED -> album.songs.maxOfOrNull { it.dateModified } ?: 0L
                MOST, FEWEST -> album.songCount.toLong()
                LONG, SHORT -> album.songs.sumOf { it.duration }
                else -> album.year.toLong()
            }
            album to value
        }.sortedBy { if (descending) -it.second else it.second }.map { it.first }
    }

    private val descending get() = this == NEW || this == MODIFIED || this == MOST || this == LONG || this == YEAR

    fun tracks(data: List<Song>, key: String): List<Song> {
        if (this == MANUAL) {
            val saved = JSONArray(prefs.getString("tracks:$key", "[]"))
            val ranks = (0 until saved.length()).associateBy { saved.getLong(it) }
            // Unseen files precede the saved sequence, even if they have old file timestamps.
            return data.sortedWith(compareBy<Song> { ranks[it.id] ?: -1 }
                .thenByDescending { it.dateAdded }.thenByDescending { it.id })
        }
        val collator = Collator.getInstance()
        return when (this) {
            LIBRARY -> data
            TITLE -> data.sortedWith { a, b -> collator.compare(a.title, b.title) }
            REVERSE -> data.sortedWith { a, b -> collator.compare(b.title, a.title) }
            ARTIST -> data.sortedWith { a, b -> collator.compare(a.artistName, b.artistName) }
            else -> data.sortedBy {
                val value = when (this) {
                    NEW, OLD -> it.dateAdded
                    MODIFIED, UNCHANGED -> it.dateModified
                    YEAR -> it.year.toLong()
                    else -> it.duration
                }
                if (descending) -value else value
            }
        }
    }

    companion object {
        private val prefs by lazy { App.getContext().getSharedPreferences("album_order", 0) }
        private fun Album.key() = folderPath ?: id.toString()
        fun saveTracks(key: String, songs: List<Song>) {
            prefs.edit().putString("tracks:$key", JSONArray(songs.map { it.id }).toString())
                .putString(key, MANUAL.name).apply()
        }

        // Import a snapshot only once. Subsequent album edits never modify a playlist.
        val needsSeed get() = !prefs.getBoolean("seeded_v1", false)

        fun seedFromPlaylists(songs: List<Song>, lists: List<PlaylistWithSongs>) {
            if (!needsSeed || songs.isEmpty()) return
            val folders = songs.groupBy { it.data.substringBeforeLast('/', "") }.filterKeys { it.isNotEmpty() }
            val claimed = linkedSetOf<String>()
            val edit = prefs.edit()
            for (list in lists) {
                val entries = list.songs.sortedBy { it.songPrimaryKey }
                val name = list.playlistEntity.playlistName.trim()
                val byName = folders.keys.singleOrNull { it.substringAfterLast('/').equals(name, true) }
                val path = byName ?: entries.map { it.data.substringBeforeLast('/', "") }
                    .distinct().singleOrNull() ?: continue
                val files = folders[path]?.associateBy { it.data } ?: continue
                val ids = entries.mapNotNull { files[it.data]?.id }.distinct()
                if (ids.isEmpty() || !claimed.add(path)) continue
                edit.putString("tracks:$path", JSONArray(ids).toString()).putString(path, MANUAL.name)
            }
            if (claimed.isEmpty()) {
                edit.putBoolean("seeded_v1", true).apply()
                return
            }
            edit.putString("positions_true", JSONArray(claimed.toList()).toString())
                .putString("grid_true", MANUAL.name).putBoolean("seeded_v1", true).apply()
        }

        fun selected(item: MenuItem) = entries.firstOrNull { it.label == item.itemId }
        fun read(key: String, fallback: AlbumOrder = TITLE) =
            entries.firstOrNull { it.name == prefs.getString(key, null) } ?: fallback
        fun save(key: String, order: AlbumOrder) = prefs.edit().putString(key, order.name).apply()
        fun savePositions(data: List<Album>, folders: Boolean) {
            prefs.edit().putString("positions_$folders", JSONArray(data.map { it.key() }).toString())
                .putString("grid_$folders", MANUAL.name).apply()
        }
    }
}
