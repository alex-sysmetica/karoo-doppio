package com.alex.karoo.doppio.kit

import android.graphics.Bitmap
import java.io.File
import java.io.IOException
import timber.log.Timber

/** One drawn case: its [bitmap], and what it was drawn from as [json], if that is of use. */
class Picture(val bitmap: Bitmap, val json: String? = null)

/**
 * Draws a list of named cases to files, for looking at and comparing. For each case the folder
 * gets `<name>-light.png`, `<name>-dark.png` and, from the light one's [Picture.json],
 * `<name>.json`. The last file says that the run is over and how: [DONE] with the count and the
 * time, or [FAILED] with the case and the stack trace. A script waits for either.
 */
object PictureRun {
    const val DONE = "DONE"
    const val FAILED = "FAILED"

    private const val PNG = "png"
    private const val JSON = "json"

    /** PNG keeps every pixel: the number only has to be there. */
    private const val PNG_QUALITY = 100

    /** Whatever a file name may not hold everywhere becomes `_`. */
    private val UNSAFE = Regex("[^A-Za-z0-9._-]")

    /**
     * Draws [names] into [folder] with [draw], on the calling thread. The pictures of an earlier
     * run go first. It never throws: a failure ends the run and is in [FAILED], and in the
     * result, which is `null` when all went well.
     */
    fun into(
        folder: File,
        names: List<String>,
        draw: (name: String, dark: Boolean) -> Picture,
    ): Throwable? {
        val began = System.nanoTime()
        var at = "before the first case"
        return try {
            clear(folder)
            val files = names.associateWith { UNSAFE.replace(it, "_") }
            check(files.values.toSet().size == names.size) { "two cases have one file name" }
            files.forEach { (name, file) ->
                at = name
                for (dark in listOf(false, true)) {
                    val picture = draw(name, dark)
                    val theme = if (dark) "dark" else "light"
                    save(picture.bitmap, File(folder, "$file-$theme.$PNG"))
                    if (!dark) picture.json?.let { File(folder, "$file.$JSON").writeText(it) }
                }
            }
            val ms = (System.nanoTime() - began) / 1_000_000
            File(folder, DONE).writeText("${names.size} cases in $ms ms\n")
            Timber.i("pictures: ${names.size} cases in $ms ms")
            null
        } catch (failure: Throwable) {
            // An Error too, such as no memory left: whoever waits for the run must hear of it.
            Timber.e(failure, "pictures: stopped at $at")
            runCatching {
                File(folder, FAILED).writeText("$at\n${failure.stackTraceToString()}")
            }
            failure
        }
    }

    private fun clear(folder: File) {
        folder.mkdirs()
        folder.listFiles().orEmpty()
            .filter { it.extension in setOf(PNG, JSON) || it.name in setOf(DONE, FAILED) }
            .forEach { if (!it.delete()) throw IOException("cannot delete ${it.name}") }
    }

    private fun save(bitmap: Bitmap, file: File) {
        val taken = file.outputStream().buffered().use {
            bitmap.compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, it)
        }
        if (!taken) throw IOException("cannot write ${file.name}")
    }
}
