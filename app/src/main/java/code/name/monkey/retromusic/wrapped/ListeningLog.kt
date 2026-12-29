package code.name.monkey.retromusic.wrapped

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.os.SystemClock
import android.util.Log
import code.name.monkey.retromusic.model.Song
import code.name.monkey.retromusic.util.PreferenceUtil
import kotlinx.coroutines.*
import java.io.File
import java.util.Calendar
import java.util.UUID
import java.util.concurrent.Executors

internal fun Calendar.dayKey() = get(Calendar.YEAR) * 10000 +
    (get(Calendar.MONTH) + 1) * 100 + get(Calendar.DAY_OF_MONTH)

internal data class Rank(val label: String, val millis: Long)
internal data class Listen(val title: String, val artist: String, val start: Long, val millis: Long, val skipped: Boolean)
internal data class Report(
    val days: Map<Int, Long>, val plays: Int, val skips: Int,
    val tops: List<List<Rank>>, val history: List<Listen>
)

internal class ListeningLog(context: Context) : SQLiteOpenHelper(
    context, File(context.noBackupFilesDir, "listening.db").path, null, 1
) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("""CREATE TABLE listens (
            session TEXT, day INTEGER, started INTEGER, song INTEGER, title TEXT,
            artist TEXT, album TEXT, folder TEXT, elapsed INTEGER, skipped INTEGER,
            PRIMARY KEY(session, day))""")
        db.execSQL("CREATE INDEX by_day ON listens(day)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    // Process lifetime, shared by the service and the report screen. Serialize reads with writes.
    private val worker = Executors.newSingleThreadExecutor().asCoroutineDispatcher()
    private val scope = CoroutineScope(SupervisorJob() + worker + CoroutineExceptionHandler { _, error ->
        Log.w("Wrapped", "Listening log unavailable", error)
    })
    private var song: Song? = null
    private var session = ""
    private var since: Long? = null
    @Volatile private var timer: Job? = null
    val active: Boolean get() = timer?.isActive == true

    fun state(track: Song, playing: Boolean) = enqueue { now, wall ->
        if (song?.id != track.id) reset()
        if (!playing || track.id < 0) {
            since = null
            timer?.cancel()
        } else if (since == null) {
            if (song == null) {
                song = track
                session = UUID.randomUUID().toString()
            }
            since = now
            timer = scope.launch {
                while (isActive) {
                    delay(15000)
                    flush(SystemClock.elapsedRealtime(), System.currentTimeMillis())
                }
            }
        }
    }

    fun finish(skipped: Boolean = false) = enqueue { _, _ ->
        if (skipped && since != null) {
            writableDatabase.execSQL("""UPDATE listens SET skipped=1 WHERE session=? AND
                day=(SELECT MAX(day) FROM listens WHERE session=?)""", arrayOf(session, session))
        }
        reset()
    }

    private fun reset() {
        timer?.cancel()
        since = null
        song = null
    }

    private fun enqueue(change: (Long, Long) -> Unit) {
        val now = SystemClock.elapsedRealtime()
        val wall = System.currentTimeMillis()
        scope.launch {
            try { flush(now, wall) } finally { change(now, wall) }
        }
    }

    // Only monotonic time contributes. Split at local midnight even across DST changes.
    private fun flush(now: Long, wall: Long) {
        val track = song ?: return
        val last = since ?: return
        if (now <= last) return
        since = now
        var start = wall - (now - last)
        val calendar = Calendar.getInstance()
        val db = writableDatabase
        db.beginTransaction()
        try {
            while (start < wall) {
                calendar.timeInMillis = start
                val day = calendar.dayKey()
                calendar.add(Calendar.DATE, 1)
                calendar.set(Calendar.HOUR_OF_DAY, 0)
                calendar.set(Calendar.MINUTE, 0)
                calendar.set(Calendar.SECOND, 0)
                calendar.set(Calendar.MILLISECOND, 0)
                val end = minOf(wall, calendar.timeInMillis)
                val folder = track.data.substringBeforeLast('/', "").substringAfterLast('/').ifBlank { track.albumName }
                db.execSQL("INSERT OR IGNORE INTO listens VALUES(?,?,?,?,?,?,?,?,0,0)",
                    arrayOf<Any>(session, day, start, track.id, track.title, track.artistName, track.albumName, folder))
                db.execSQL("UPDATE listens SET elapsed=elapsed+? WHERE session=? AND day=?",
                    arrayOf<Any>(end - start, session, day))
                start = end
            }
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
    }

    suspend fun report(first: Int, last: Int, limit: Int, skipsOnly: Boolean) = withContext(worker) {
        flush(SystemClock.elapsedRealtime(), System.currentTimeMillis())
        val where = " FROM listens WHERE day BETWEEN ? AND ? "
        fun <T> query(fields: String, tail: String, read: android.database.Cursor.() -> T) =
            readableDatabase.rawQuery("SELECT " + fields + where + tail,
                arrayOf(first.toString(), last.toString())).use { cursor ->
                buildList { while (cursor.moveToNext()) add(cursor.read()) }
            }
        val days = query("day,SUM(elapsed)", "GROUP BY day ORDER BY day") { getInt(0) to getLong(1) }.toMap()
        val counts = query("COUNT(DISTINCT session),SUM(skipped)", "") { getInt(0) to getInt(1) }.first()
        val album = if (PreferenceUtil.albumsByFolder) "folder" else "album"
        val tops = listOf("title || ' · ' || artist" to "song", "artist" to "artist", album to album).map { (label, group) ->
            query("$label,SUM(elapsed)", "GROUP BY $group ORDER BY 2 DESC,1 LIMIT 5") {
                Rank(getString(0), getLong(1))
            }
        }
        val filter = if (skipsOnly) "HAVING MAX(skipped)=1" else ""
        val history = query("title,artist,MIN(started),SUM(elapsed),MAX(skipped)",
            "GROUP BY session $filter ORDER BY 3 DESC LIMIT $limit") {
            Listen(getString(0), getString(1), getLong(2), getLong(3), getInt(4) == 1)
        }
        Report(days, counts.first, counts.second, tops, history)
    }
}
