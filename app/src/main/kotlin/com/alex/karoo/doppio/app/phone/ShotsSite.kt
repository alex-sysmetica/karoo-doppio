package com.alex.karoo.doppio.app.phone

import android.graphics.Bitmap
import android.util.Base64
import com.alex.karoo.doppio.app.capture.CaptureShelf
import com.alex.karoo.doppio.app.shell.CaptureItem
import com.alex.karoo.doppio.app.shell.PhoneLinks
import com.alex.karoo.doppio.app.shell.web.ShotsWebPage
import com.alex.karoo.doppio.kit.phone.PhoneAnswer
import com.alex.karoo.doppio.kit.phone.PhoneRequest
import com.alex.karoo.doppio.kit.phone.PhoneSite
import java.io.ByteArrayOutputStream
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import java.util.concurrent.ConcurrentHashMap

/**
 * The screenshots and videos for a phone (KE-238): the pages of [ShotsWebPage], the files of
 * [shelf], which a phone can delete too, and what every page of Doppio's needs ([files]). [page]
 * gives the pages in the rider's language, voice and colour as they are now.
 */
class ShotsSite(
    private val shelf: CaptureShelf,
    private val files: WebFiles,
    private val page: () -> ShotsWebPage,
) : PhoneSite {
    /**
     * A `POST` deletes a capture, and does nothing else. Any other is answered as a `GET`: Safari
     * sends the form of the last page again when it is asked to load that page anew.
     */
    override val takesPosts: Boolean get() = true

    override fun answer(request: PhoneRequest): PhoneAnswer? {
        if (request.post && request.path.endsWith("/${ShotsWebPage.DELETE}")) {
            return delete(request.path)
        }
        files.answer(request.path)?.let { return it }
        val shots = shelf.items.value
        if (request.path.isEmpty()) {
            return PhoneAnswer.page(page().all(shots, request.query[ShotsWebPage.FROM]))
        }
        val part = request.path.substringAfter('/', "")
        val shot = shots.firstOrNull { it.id == request.path.substringBefore('/') }
        if (shot == null) {
            // Deleted since its code was shown: whoever opens it sees those that are there.
            val opened = PhoneLinks.known("${PhoneLinks.SHOTS}/${request.path}")
            return if (opened) PhoneAnswer.page(page().instead(shots)) else null
        }
        return when (part) {
            "" -> PhoneAnswer.page(page().one(shots, shot, picture(shot)))
            ShotsWebPage.FILE -> file(shot, save = false)
            ShotsWebPage.STILL -> if (shot.video) still(shot) else null
            ShotsWebPage.SAVE -> file(shot, save = true)
            else -> null
        }
    }

    /**
     * Deletes the capture of `<id>/delete`, and tells how much of the storage is used now. One that
     * is gone already is as good as deleted: the answer to a first try may not have come through.
     */
    private fun delete(path: String): PhoneAnswer? {
        val id = path.removeSuffix("/${ShotsWebPage.DELETE}")
        val known = PhoneLinks.known("${PhoneLinks.SHOTS}/$id")
        if (!known || isSaved(id) || !shelf.delete(id)) return null
        return PhoneAnswer.bytes("text/plain; charset=utf-8", page().storage().toByteArray())
    }

    private fun file(shot: CaptureItem, save: Boolean): PhoneAnswer? =
        shelf.file(shot.id)?.let { stored ->
            val open = if (save) ({ Saved(shot.id, stored.open()) }) else stored.open
            PhoneAnswer(stored.type, stored.size, stored.name.takeIf { save }, open = open)
        }

    /**
     * When a phone last took a part of a capture that it saves. Until it has all of it the capture
     * is not deleted: a link that breaks then would leave a piece on the phone and nothing here.
     */
    private val saves = ConcurrentHashMap<String, Long>()

    private fun isSaved(id: String): Boolean =
        saves[id]?.let { System.nanoTime() - it < STILL_NS } == true

    private inner class Saved(private val id: String, from: InputStream) :
        FilterInputStream(from) {
        override fun read(into: ByteArray, at: Int, count: Int): Int {
            saves[id] = System.nanoTime()
            return super.read(into, at, count)
        }

        override fun close() {
            saves -= id
            super.close()
        }
    }

    /** The screenshot as a `data:` address; `null` for a video, and for a file that is gone. */
    private fun picture(shot: CaptureItem): String? = try {
        shelf.file(shot.id)?.takeIf { !shot.video }?.let { stored ->
            val bytes = stored.open().use { it.readBytes() }
            "data:${stored.type};base64," + Base64.encodeToString(bytes, Base64.NO_WRAP)
        }
    } catch (_: IOException) {
        null
    }

    private fun still(shot: CaptureItem): PhoneAnswer? {
        val frame = shelf.firstFrame(shot.id) ?: return null
        val out = ByteArrayOutputStream()
        frame.compress(Bitmap.CompressFormat.JPEG, STILL_QUALITY, out)
        frame.recycle()
        return PhoneAnswer.bytes("image/jpeg", out.toByteArray())
    }

    private companion object {
        const val STILL_QUALITY = 85

        /** A phone that has taken nothing for so long has left. */
        const val STILL_NS = 5_000_000_000L
    }
}
