package com.alex.karoo.doppio.app.probe

import android.content.Context
import android.os.SystemClock
import android.util.Log
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import timber.log.Timber

/**
 * The probe's log: `files/probe.log` of the probe app, and the same lines in logcat under the
 * tag `DoppioProbe`. One line per entry:
 *
 *     <local date and time> <ms since boot> <level> <area> <key=value …>
 *
 * Areas: `svc` (the extension service), `view` (a tile's views), `frame` (a sent frame),
 * `tile` (a tile's own stream), `stream` (the Karoo's streams), `ride`, `page`, `clock`,
 * `glyph`, `act` (the activity), `key`, `cfg` (a configuration change) and `sdk` (the Karoo
 * library's own log, INFO and up). No line holds a position or a serial number.
 *
 * At [MAX_BYTES] the file moves to `probe.log.1`, so at most two files are kept.
 */
object ProbeLog {
    private const val TAG = "DoppioProbe"
    private const val FILE = "probe.log"
    private const val MAX_BYTES = 16L * 1024 * 1024
    private const val TAIL = 24

    private var file: File? = null
    private val time = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.ROOT)
    private val tail = ArrayDeque<String>()

    /** Opens the file once per process and plants the tree that copies the library's log. */
    @Synchronized
    fun init(context: Context) {
        if (file != null) return
        file = File(context.applicationContext.filesDir, FILE)
        Timber.plant(SdkTree)
        write(Log.INFO, "log", "open file=$FILE max=${MAX_BYTES}B")
    }

    fun i(area: String, message: String) = write(Log.INFO, area, message)

    fun w(area: String, message: String) = write(Log.WARN, area, message)

    fun e(area: String, message: String) = write(Log.ERROR, area, message)

    /** The last lines, the newest last, for the activity's screen. */
    @Synchronized
    fun recent(): List<String> = tail.toList()

    @Synchronized
    private fun write(priority: Int, area: String, message: String) {
        val level = when (priority) {
            Log.ERROR -> "E"
            Log.WARN -> "W"
            else -> "I"
        }
        val line = "${time.format(Date())} ${SystemClock.elapsedRealtime()} $level $area " +
            message.replace('\n', ' ')
        Log.println(priority, TAG, line)
        tail.addLast(line)
        while (tail.size > TAIL) tail.removeFirst()
        val f = file ?: return
        try {
            if (f.length() > MAX_BYTES) f.renameTo(File(f.parentFile, "$FILE.1"))
            f.appendText(line + "\n")
        } catch (e: IOException) {
            Log.w(TAG, "probe log: write failed", e)
        }
    }

    /** Copies what the Karoo library logs (a bind, an `updateView` sent too soon) into the log. */
    private object SdkTree : Timber.Tree() {
        override fun isLoggable(tag: String?, priority: Int): Boolean = priority >= Log.INFO

        override fun log(priority: Int, tag: String?, message: String, t: Throwable?) {
            val cause = t?.let { " ${it.javaClass.simpleName}: ${it.message}" }.orEmpty()
            write(priority, "sdk", "${tag ?: "-"} $message$cause")
        }
    }
}
