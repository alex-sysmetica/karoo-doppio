package com.alex.karoo.doppio.app.log

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * The files of the debug logs, `debug-<number>-<time>.txt`, the number rising with every file:
 * `debug-0042-2026-12-21-190501.txt`. [begin] asks for a new file, and a file that is full goes
 * on in a next one. Each file begins with the lines of [header], so it can be read on its own.
 *
 * [folders]: where they can go, the best one first, asked again for each new file; `null` for one
 * that is not there now. Shared storage can be missing while a Karoo starts, so the files then go
 * to the next folder. Once the best one works, all that is in the others is moved there: the
 * folders are the log's own. The moved files are numbered on from the ones that are there.
 *
 * No file stays open between two writes: Android ends every process that holds a file on shared
 * storage when it has to take that storage away, and Doppio's process draws the ride's fields.
 *
 * The oldest files go once all of them are over [limits], never the one being written. The order
 * is the number's: a Karoo's clock can step back.
 *
 * A failure of the storage is never thrown. The text goes to a new file, in the next folder if it
 * must; when that fails too it is lost, and a new file is tried [RETRY_MS] later. [onFailure]
 * gets the first of a run of failures. [uptime] is a clock in ms that never steps back.
 *
 * Not thread-safe: one thread calls it.
 */
class LogFiles(
    private val folders: () -> List<File?>,
    private val header: () -> List<String>,
    private val uptime: () -> Long,
    private val now: () -> LocalDateTime = LocalDateTime::now,
    private val limits: Limits = Limits(),
    private val onFailure: (Exception) -> Unit = {},
) {
    /** The bytes of one file, the bytes of all files, and how many files there are at most. */
    data class Limits(
        val fileBytes: Long = 4L * 1024 * 1024,
        val totalBytes: Long = 64L * 1024 * 1024,
        val files: Int = 200,
    )

    /** The file being written. [rank]: its folder's place in [folders], 0 for the best. */
    private class Current(val file: File, val rank: Int, var bytes: Long)

    private var current: Current? = null

    /** No new file is tried before this time: after a failure, and while the best folder fails. */
    private var retryAt = Long.MIN_VALUE
    private var failing = false
    private var syncedAt = Long.MIN_VALUE

    /** The folder of the file being written; `null` before the first one. */
    val folder: File? get() = current?.file?.parentFile

    /** The next [write] begins a new file, at once. */
    fun begin() {
        current = null
        retryAt = Long.MIN_VALUE
    }

    /**
     * Appends [text], which ends its own last line. With [sync] it is on the disk when this
     * returns, so it outlives a Karoo that is switched off hard; else at most [SYNC_MS] later
     * than the write that follows.
     */
    fun write(text: String, sync: Boolean = false) {
        if (text.isEmpty()) return
        val bytes = text.toByteArray()
        // One that someone deleted would come back without its header.
        if (current?.file?.exists() == false) begin()
        val full = current?.let { it.bytes + bytes.size > limits.fileBytes } == true
        if (full) {
            // Its last lines too: every later sync is another file's.
            current?.let { add(it, ByteArray(0), sync = true) }
            begin()
        }
        val before = current
        val here = place() ?: return
        if (add(here, bytes, sync)) return
        if (here === before) {
            // The file worked until now: once more, in a new one.
            retryAt = Long.MIN_VALUE
            place()?.let { if (!add(it, bytes, sync)) it.file.delete() }
        } else {
            // A full disk can take a header and not the text: no file with a header alone stays.
            here.file.delete()
        }
    }

    private fun add(to: Current, bytes: ByteArray, sync: Boolean): Boolean {
        val time = uptime()
        val flush = sync || syncedAt == Long.MIN_VALUE || time - syncedAt >= SYNC_MS
        try {
            append(to.file, bytes, flush)
        } catch (e: IOException) {
            failed(e)
            return false
        } catch (e: SecurityException) {
            failed(e)
            return false
        }
        to.bytes += bytes.size
        if (flush) syncedAt = time
        return true
    }

    /** The file to write to: the current one, or a new one where the current will not do. */
    private fun place(): Current? {
        val here = current
        if (here != null && here.rank == 0) return here
        if (retryAt != Long.MIN_VALUE && uptime() < retryAt) return here
        retryAt = uptime() + RETRY_MS
        var last: Exception? = null
        val all = folders()
        for ((rank, folder) in all.withIndex()) {
            // No folder is better than the one in use: go on there.
            if (here != null && rank >= here.rank) return here
            try {
                return open(folder, rank, all).also {
                    current = it
                    failing = false
                }
            } catch (e: IOException) {
                last = e
            } catch (e: SecurityException) {
                last = e
            }
        }
        failed(last ?: IOException("no folder"))
        return null
    }

    private fun failed(e: Exception) {
        current = null
        retryAt = uptime() + RETRY_MS
        if (!failing) onFailure(e)
        failing = true
    }

    /** A new file in [folder] with its header. Older files go only once it is written. */
    private fun open(folder: File?, rank: Int, all: List<File?>): Current {
        if (folder == null) throw IOException("no folder $rank")
        if (!folder.isDirectory && !folder.mkdirs()) throw IOException("cannot make folder $rank")
        // The files that wait in the other folders are older than this one: their numbers first.
        val others = if (rank == 0) all.drop(1).filterNotNull() else emptyList()
        val moving = others.flatMap(::logs).sortedBy(::numberOf)
        val first = 1 + (logs(folder).maxOfOrNull(::numberOf) ?: 0)
        val file = File(folder, name(first + moving.size, now().format(STAMP)))
        val top = head().joinToString("") { "$it\n" }.toByteArray()
        try {
            append(file, top, sync = true)
        } catch (e: IOException) {
            // A full disk can still make empty files: they would push out the good ones.
            file.delete()
            throw e
        }
        moving.forEachIndexed { i, from -> move(from, File(folder, name(first + i, timeOf(from)))) }
        others.flatMap { it.listFiles().orEmpty().filter(File::isFile) - logs(it).toSet() }
            .forEach { move(it, File(folder, it.name)) }
        prune(folder, file)
        return Current(file, rank, top.size.toLong())
    }

    /** The header: a file without one is still worth writing. */
    private fun head(): List<String> = try {
        header()
    } catch (e: RuntimeException) {
        listOf("header failed: $e")
    }

    private fun append(file: File, bytes: ByteArray, sync: Boolean) {
        FileOutputStream(file, true).use {
            it.write(bytes)
            if (sync) it.fd.sync()
        }
    }

    /**
     * Moves [from] over [to], on another storage. One that cannot be moved, as on a full disk,
     * stays, and gets a later number when it can. The original goes once the copy is on the disk.
     */
    private fun move(from: File, to: File) {
        try {
            FileOutputStream(to).use { out ->
                from.inputStream().use { it.copyTo(out) }
                out.fd.sync()
            }
            from.delete()
        } catch (_: IOException) {
            to.delete()
        }
    }

    private fun prune(folder: File, keep: File) {
        var bytes = limits.fileBytes
        var count = 1
        for (file in logs(folder).filter { it != keep }.sortedByDescending(::numberOf)) {
            bytes += file.length()
            count += 1
            if (count > limits.files || bytes > limits.totalBytes) file.delete()
        }
    }

    private fun logs(folder: File): List<File> =
        folder.listFiles { file -> NAME.matches(file.name) }.orEmpty().toList()

    private fun name(number: Int, time: String): String =
        "$PREFIX${number.toString().padStart(DIGITS, '0')}-$time$SUFFIX"

    private fun numberOf(file: File): Int =
        NAME.matchEntire(file.name)?.groupValues?.get(1)?.toIntOrNull() ?: 0

    private fun timeOf(file: File): String =
        NAME.matchEntire(file.name)?.groupValues?.get(2).orEmpty()

    companion object {
        /** The wait before a new file after the storage failed. */
        const val RETRY_MS = 30_000L

        /** The most a written line waits for the disk itself. */
        const val SYNC_MS = 10_000L

        private const val PREFIX = "debug-"
        private const val SUFFIX = ".txt"
        private const val DIGITS = 4
        private val NAME = Regex("debug-(\\d+)-(.*)\\.txt")
        private val STAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd-HHmmss")
    }
}
