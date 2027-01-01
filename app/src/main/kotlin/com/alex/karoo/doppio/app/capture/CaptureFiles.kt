package com.alex.karoo.doppio.app.capture

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import java.io.File
import java.io.IOException
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException

/**
 * Where the captures are kept (KE-216): `Pictures/Doppio` and `Movies/Doppio` in the Karoo's own
 * storage, where a computer on USB finds them. Doppio needs no permission for files of its own
 * there since Android 10; on an older one they go to the same folders inside the app's part of
 * the storage. The calls read and write the storage: never on the main thread.
 */
class CaptureFiles(private val context: Context) {
    /** A file that is being written. One of [keep] and [drop] ends it. */
    class Target(
        val file: ParcelFileDescriptor,
        private val keep: () -> Unit,
        private val drop: () -> Unit,
    ) {
        /** It is written in full: other apps may see it from now on. */
        fun keep() {
            file.close()
            keep.invoke()
        }

        /** Nothing of it stays. */
        fun drop() {
            file.close()
            drop.invoke()
        }
    }

    /** @throws IOException when the storage gives no file. */
    fun create(kind: CaptureKind, at: LocalDateTime): Target {
        val name = nameOf(kind, at)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            shared(kind, name)
        } else {
            own(kind, name)
        }
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun shared(kind: CaptureKind, name: String): Target {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, kind.mime)
            put(MediaStore.MediaColumns.RELATIVE_PATH, folderOf(kind))
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = resolver.insert(collection(kind), values) ?: throw IOException("no row for $name")
        val file = try {
            resolver.openFileDescriptor(uri, "rw")
        } catch (e: IOException) {
            resolver.delete(uri, null, null)
            throw e
        } ?: throw IOException("no file for $name")
        val done = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
        return Target(
            file,
            keep = { resolver.update(uri, done, null, null) },
            drop = { resolver.delete(uri, null, null) },
        )
    }

    private fun own(kind: CaptureKind, name: String): Target {
        val folder = File(context.getExternalFilesDir(kind.folder), FOLDER)
        if (!folder.isDirectory && !folder.mkdirs()) throw IOException("no folder for $name")
        val file = File(folder, name)
        val mode = ParcelFileDescriptor.MODE_CREATE or ParcelFileDescriptor.MODE_READ_WRITE or
            ParcelFileDescriptor.MODE_TRUNCATE
        return Target(ParcelFileDescriptor.open(file, mode), keep = {}, drop = { file.delete() })
    }

    companion object {
        private const val FOLDER = "Doppio"
        private val STAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss")
        private const val STAMP_LENGTH = 19

        /** `Doppio_2026-12-20_09-41-07.png`: two in one second get a number from Android. */
        fun nameOf(kind: CaptureKind, at: LocalDateTime): String =
            "Doppio_${STAMP.format(at)}.${kind.ending}"

        /** The time in a name that [nameOf] made; `null` for a file with another name. */
        fun timeOf(name: String): LocalDateTime? = try {
            LocalDateTime.parse(name.removePrefix("Doppio_").take(STAMP_LENGTH), STAMP)
        } catch (_: DateTimeParseException) {
            null
        }

        /** Where the captures of [kind] are, seen from the top of the Karoo's storage. */
        fun folderOf(kind: CaptureKind): String = "${kind.folder}/$FOLDER"

        /** The part of Android's list of media that the captures of [kind] are in. */
        @RequiresApi(Build.VERSION_CODES.Q)
        fun collection(kind: CaptureKind): Uri = when (kind) {
            CaptureKind.SCREENSHOT ->
                MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            CaptureKind.VIDEO ->
                MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        }

        private val CaptureKind.ending: String
            get() = if (this == CaptureKind.SCREENSHOT) "png" else "mp4"

        private val CaptureKind.mime: String
            get() = if (this == CaptureKind.SCREENSHOT) "image/png" else "video/mp4"

        private val CaptureKind.folder: String
            get() = when (this) {
                CaptureKind.SCREENSHOT -> Environment.DIRECTORY_PICTURES
                CaptureKind.VIDEO -> Environment.DIRECTORY_MOVIES
            }
    }
}
