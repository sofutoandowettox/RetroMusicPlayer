package code.name.monkey.retromusic.glide

import android.graphics.Bitmap
import android.net.Uri
import code.name.monkey.retromusic.App
import com.bumptech.glide.Glide
import com.bumptech.glide.load.engine.DiskCacheStrategy
import java.io.File

internal object AlbumArtwork {
    private val context get() = App.getContext()
    private val preferences by lazy { context.getSharedPreferences("album_artwork", 0) }

    fun get(albumId: Long): File? =
        preferences.getString(albumId.toString(), null)?.let { File(context.filesDir, it) }

    // Only called on IO. Publish a new filename after encoding so Glide never caches
    // a partial image or reuses the previous cover under the same model key.
    @Synchronized
    fun replace(albumId: Long, uri: Uri?) {
        val old = get(albumId)
        val file = uri?.let { save(it) }
        check(preferences.edit().putString(albumId.toString(), file?.name).commit())
        old?.delete()
    }

    private fun save(uri: Uri): File {
        val glide = Glide.with(context)
        val request = glide.asBitmap().load(uri).diskCacheStrategy(DiskCacheStrategy.NONE)
            .skipMemoryCache(true).centerCrop().submit(1200, 1200)
        try {
            val bitmap = request.get()
            val file = File.createTempFile("cover-", ".jpg", context.filesDir)
            try {
                file.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.JPEG, 93, it)) }
                return file
            } catch (e: Exception) {
                file.delete()
                throw e
            }
        } finally {
            glide.clear(request)
        }
    }
}
