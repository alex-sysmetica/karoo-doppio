package com.alex.karoo.doppio.app.ui

import android.graphics.Bitmap
import android.net.Uri
import android.util.LruCache
import com.alex.karoo.doppio.app.capture.CaptureShelf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The pictures on the page Screenshots and on the page of one (KE-238), read off the main thread,
 * two at a time, and kept while there is room. Main thread only. [scope] is the page's.
 */
class CaptureThumbs(private val shelf: CaptureShelf, private val scope: CoroutineScope) {
    private val lane = Dispatchers.IO.limitedParallelism(2)
    private val kept = object : LruCache<String, Bitmap>(ROOM) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.allocationByteCount
    }

    /** The picture of [id] that was read [w] wide, when it is still here. */
    fun now(id: String, w: Int): Bitmap? = kept[key(id, w)]

    private fun key(id: String, w: Int) = "$id/$w"

    /** Where the video [id] is, to be played. */
    fun uri(id: String): Uri? = shelf.uriOf(id)

    /** Reads the picture of [id], [w] × [h] or a little more, and gives it to [then]. */
    fun load(id: String, w: Int, h: Int, then: (Bitmap) -> Unit): Job = scope.launch {
        val read = withContext(lane) { shelf.picture(id, w, h) } ?: return@launch
        kept.put(key(id, w), read)
        then(read)
    }

    private companion object {
        /** About twenty small pictures and three large ones: what is on screen and beside it. */
        const val ROOM = 12 * 1024 * 1024
    }
}
