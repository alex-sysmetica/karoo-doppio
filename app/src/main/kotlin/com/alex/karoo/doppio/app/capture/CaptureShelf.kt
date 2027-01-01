package com.alex.karoo.doppio.app.capture

import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.database.Cursor
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Size
import androidx.annotation.RequiresApi
import com.alex.karoo.doppio.app.ride.RideLog
import com.alex.karoo.doppio.app.shell.CaptureItem
import java.io.IOException
import java.io.InputStream
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * The screenshots and videos that [CaptureFiles] has kept, read back (KE-238). Android gives an
 * app its own files there without a permission, and no others: those of a Doppio that was
 * uninstalled since are not among them.
 *
 * [items] is as the last [refresh] found them, the newest first. All else reads the storage, so
 * never on the main thread. Before Android 10 there is no list: the Karoo 3 has a newer one.
 */
class CaptureShelf(context: Context, private val scope: CoroutineScope, private val log: RideLog) {
    /** A capture's file: its [name], its [type] and its [size] in bytes. */
    class Stored(val name: String, val type: String, val size: Long, val open: () -> InputStream)

    private val resolver: ContentResolver = context.contentResolver
    private val found = MutableStateFlow<List<CaptureItem>>(emptyList())

    /**
     * The ids that were deleted, which Android gives to no other file. A list that was read before
     * that still has them. Locked with each change of [found], so none of them comes back.
     */
    private val deleted = HashSet<String>()

    val items: StateFlow<List<CaptureItem>> get() = found

    /** Looks again. Any thread. */
    fun refresh() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
        scope.launch(Dispatchers.IO) {
            // Without an answer from Android the list is as it was, not empty.
            val shots = list(CaptureKind.SCREENSHOT) ?: return@launch
            val videos = list(CaptureKind.VIDEO) ?: return@launch
            val all = (shots + videos).sortedByDescending { it.at }
            synchronized(deleted) { found.value = all.filterNot { it.id in deleted } }
            log.d { "shelf captures=${found.value.size}" }
        }
    }

    /** The file of the capture [id]; `null` when it is gone, or was never Doppio's. */
    fun file(id: String): Stored? {
        val uri = uriOf(id) ?: return null
        val columns = arrayOf(
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.MIME_TYPE,
            MediaStore.MediaColumns.SIZE,
        )
        return resolver.query(uri, columns, null, null, null)?.use { row ->
            if (!row.moveToFirst()) return null
            Stored(row.getString(0), row.getString(1), row.getLong(2)) {
                resolver.openInputStream(uri) ?: throw IOException("no file for $id")
            }
        }
    }

    /**
     * Deletes the capture [id] for good; one that is gone already is as good as deleted. `false`:
     * it is still there. Android lets an app delete its own files there, and no others.
     */
    fun delete(id: String): Boolean {
        val uri = uriOf(id) ?: return false
        val deleted = try {
            resolver.delete(uri, null, null) > 0
        } catch (e: RuntimeException) {
            // Refused, not there any more, or the storage's own trouble in one of several classes.
            log.w("shelf.delete $id: $e")
            false
        }
        val gone = deleted || isMissing(uri)
        log.i("shelf.delete $id gone=$gone")
        if (gone) drop(id)
        return gone
    }

    private fun drop(id: String) = synchronized(deleted) {
        deleted += id
        found.update { all -> all.filterNot { it.id == id } }
    }

    /** Deletes the capture [id] off the main thread. It is off the list at once, or back on it. */
    fun deleteSoon(id: String) {
        drop(id)
        scope.launch(Dispatchers.IO) {
            if (delete(id)) return@launch
            synchronized(deleted) { deleted -= id }
            refresh()
        }
    }

    /** Android says that there is no such file; no answer at all is not that. */
    private fun isMissing(uri: Uri): Boolean = try {
        val columns = arrayOf(MediaStore.MediaColumns._ID)
        resolver.query(uri, columns, null, null, null)?.use { it.count == 0 } == true
    } catch (e: RuntimeException) {
        log.w("shelf.missing: $e")
        false
    }

    /**
     * The picture of the capture [id], a video's first frame, for a place of [w] × [h]; `null` when
     * there is none. Android keeps small ones ready, which are too coarse from [LARGE] on: there it
     * is the capture itself, in its own size.
     */
    fun picture(id: String, w: Int, h: Int): Bitmap? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        val uri = uriOf(id) ?: return null
        if (w >= LARGE && id.startsWith(VIDEO)) return firstFrame(id)
        return try {
            if (w >= LARGE) {
                resolver.openInputStream(uri)?.use(BitmapFactory::decodeStream)
            } else {
                resolver.loadThumbnail(uri, Size(w, h), null)
            }
        } catch (e: IOException) {
            log.w("shelf.picture $id: $e")
            null
        } catch (e: RuntimeException) {
            log.w("shelf.picture $id: $e")
            null
        }
    }

    /** The first frame of the video [id] in its own size; `null` when it cannot be read. */
    fun firstFrame(id: String): Bitmap? {
        val uri = uriOf(id) ?: return null
        val video = MediaMetadataRetriever()
        return try {
            resolver.openFileDescriptor(uri, "r")?.use {
                video.setDataSource(it.fileDescriptor)
                video.getFrameAtTime(0)
            }
        } catch (e: IOException) {
            log.w("shelf.frame $id: $e")
            null
        } catch (e: RuntimeException) {
            // What the retriever throws for a file it cannot read, of no class of its own.
            log.w("shelf.frame $id: $e")
            null
        } finally {
            video.release()
        }
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun list(kind: CaptureKind): List<CaptureItem>? {
        val video = kind == CaptureKind.VIDEO
        val columns = listOfNotNull(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.DATE_ADDED,
            MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.DURATION.takeIf { video },
        )
        val folder = "${CaptureFiles.folderOf(kind)}/"
        return resolver.query(
            CaptureFiles.collection(kind),
            columns.toTypedArray(),
            "${MediaStore.MediaColumns.RELATIVE_PATH} = ?",
            arrayOf(folder),
            null,
        )?.use { rows -> rows.map { item(it, video) } }
    }

    private fun item(row: Cursor, video: Boolean): CaptureItem {
        val added = Instant.ofEpochSecond(row.getLong(2))
        return CaptureItem(
            id = (if (video) VIDEO else SHOT) + row.getLong(0),
            video = video,
            // The name has the moment of the tap; the storage, when the file was begun.
            at = CaptureFiles.timeOf(row.getString(1))
                ?: LocalDateTime.ofInstant(added, ZoneId.systemDefault()),
            seconds = if (video) Math.round(row.getLong(4) / 1_000f) else 0,
            bytes = row.getLong(3),
        )
    }

    private fun <T> Cursor.map(of: (Cursor) -> T): List<T> =
        buildList(count) { while (moveToNext()) add(of(this@map)) }

    /** Where the capture [id] is in Android's list; `null` for what is no id of one. */
    fun uriOf(id: String): Uri? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        val kind = when (id.take(1)) {
            SHOT -> CaptureKind.SCREENSHOT
            VIDEO -> CaptureKind.VIDEO
            else -> return null
        }
        val n = id.drop(1).toLongOrNull() ?: return null
        return ContentUris.withAppendedId(CaptureFiles.collection(kind), n)
    }

    private companion object {
        /** The first letter of an id. */
        const val SHOT = "s"
        const val VIDEO = "v"

        /** The width in px from which on Android's small pictures do not do. */
        const val LARGE = 240
    }
}
