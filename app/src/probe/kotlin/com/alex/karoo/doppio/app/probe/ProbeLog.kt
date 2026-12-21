package com.alex.karoo.doppio.app.probe

import android.content.Context
import android.os.SystemClock
import android.util.Log
import com.alex.karoo.doppio.kit.LogLine
import com.alex.karoo.doppio.kit.TwoFileLog
import java.io.File
import java.io.IOException
import java.time.ZoneId
import timber.log.Timber

/**
 * The probe's log: `files/probe.log` of the probe app, and the same lines in logcat under the
 * tag `DoppioProbe`. One line per entry ([LogLine]):
 *
 *     <local date and time> <level> <ms since boot> <area> <key=value …>
 *
 * Areas: `svc` (the extension service), `view` (a tile's views), `frame` (a sent frame),
 * `tile` (a tile's own stream), `stream` (the Karoo's streams), `ride`, `page`, `clock`,
 * `glyph`, `act` (the activity), `key`, `cfg` (a configuration change) and `sdk` (the Karoo
 * library's own log, INFO and up). No line holds a position or a serial number.
 *
 * At [FULL_BYTES] the lines move on to `probe.log.1` ([TwoFileLog]).
 */
object ProbeLog {
    private const val TAG = "DoppioProbe"
    private const val FILE = "probe.log"
    private const val FULL_BYTES = 16L * 1024 * 1024

    /** The lines the activity's screen has room for. */
    private const val ON_SCREEN = 24

    private var disk: TwoFileLog? = null
    private val latest = ArrayDeque<String>(ON_SCREEN)

    /** Opens the file once per process and plants the tree that copies the library's log. */
    @Synchronized
    fun init(context: Context) {
        if (disk != null) return
        val folder = context.applicationContext.filesDir
        disk = TwoFileLog(File(folder, FILE), File(folder, "$FILE.1"), FULL_BYTES)
        Timber.plant(SdkTree)
        add(Log.INFO, "log", "open file=$FILE max=${FULL_BYTES}B")
    }

    fun i(area: String, message: String) = add(Log.INFO, area, message)

    fun w(area: String, message: String) = add(Log.WARN, area, message)

    fun e(area: String, message: String) = add(Log.ERROR, area, message)

    /** The last lines, the newest last, for the activity's screen. */
    @Synchronized
    fun recent(): List<String> = latest.toList()

    @Synchronized
    private fun add(priority: Int, area: String, text: String, error: Throwable? = null) {
        val entry = "${SystemClock.elapsedRealtime()} $area $text"
        val zone = ZoneId.systemDefault()
        val line = LogLine.of(System.currentTimeMillis(), zone, priority, entry, error)
        if (latest.size == ON_SCREEN) latest.removeFirst()
        latest += line
        Log.println(priority, TAG, line)
        try {
            disk?.add(line)
        } catch (e: IOException) {
            Log.e(TAG, "this line is not in the file", e)
        }
    }

    /** Copies what the Karoo library logs (a bind, an `updateView` sent too soon) into the log. */
    private object SdkTree : Timber.Tree() {
        override fun isLoggable(tag: String?, priority: Int): Boolean = priority >= Log.INFO

        override fun log(priority: Int, tag: String?, message: String, t: Throwable?) =
            add(priority, "sdk", "${tag ?: "-"} $message", t)
    }
}
