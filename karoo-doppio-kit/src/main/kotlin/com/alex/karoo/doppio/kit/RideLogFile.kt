package com.alex.karoo.doppio.kit

import android.content.Context
import android.util.Log
import java.io.File
import java.time.ZoneId
import java.util.concurrent.Executor
import java.util.concurrent.Executors
import timber.log.Timber

/**
 * A Timber tree that keeps the entries of level info and up on the disk, one line for each: the
 * newest in [FILE], those before them in [OLDER_FILE], in the app's own files.
 *
 * Plant it once per process: each planted log writes every entry. A caller never waits for the
 * file: the entries are written in their order on a thread of the log's own. An entry that cannot
 * be written, as on a full disk, is lost without a word: telling Timber would only make the next
 * one, and nothing thrown there may end the process.
 */
class RideLogFile internal constructor(
    folder: File,
    opening: String,
    private val writing: Executor,
    private val clock: () -> Long,
) : Timber.Tree() {
    /** The log of the app of [context]. It opens with the app's id and version. */
    constructor(context: Context) : this(
        context.filesDir,
        InstalledApp.of(context).run { "app $id, version $versionName ($versionCode)" },
        Executors.newSingleThreadExecutor { work ->
            Thread(work, "ride-log").apply { isDaemon = true }
        },
        System::currentTimeMillis,
    )

    private val file = TwoFileLog(File(folder, FILE), File(folder, OLDER_FILE), FULL_BYTES)

    init {
        write(Log.INFO, opening, null)
    }

    override fun isLoggable(tag: String?, priority: Int): Boolean = priority >= Log.INFO

    override fun log(priority: Int, tag: String?, message: String, t: Throwable?) =
        write(priority, message, t)

    private fun write(priority: Int, text: String, error: Throwable?) {
        val at = clock()
        writing.execute {
            try {
                file.add(LogLine.of(at, ZoneId.systemDefault(), priority, text, error))
            } catch (_: Exception) {
                // Lost, as said above.
            }
        }
    }

    internal companion object {
        const val FILE = "ridelog.txt"
        const val OLDER_FILE = "ridelog.1.txt"
        const val FULL_BYTES = 256L * 1024
    }
}
