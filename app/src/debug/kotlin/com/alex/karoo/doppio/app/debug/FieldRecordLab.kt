package com.alex.karoo.doppio.app.debug

import android.content.Context
import android.os.SystemClock
import com.alex.karoo.doppio.app.core.field.FieldFormat
import com.alex.karoo.doppio.app.core.field.FieldRecorder
import com.alex.karoo.doppio.app.core.field.RecordingMetrics
import com.alex.karoo.doppio.app.field.AndroidFieldMetrics
import com.alex.karoo.doppio.app.field.FieldIconPaths
import com.alex.karoo.doppio.app.field.FontBook
import com.alex.karoo.doppio.app.field.LabFixtures
import java.io.File

/**
 * DEBUG BUILDS ONLY: records the field fixtures from the code on this device (KE-123).
 * `FieldRecorder` runs the field case table through the field engine on the rider's rules, with
 * the device's metrics (`AndroidFieldMetrics`) kept as they are asked, and asks the previous
 * recording's text queries again so the tests that measure outside the table keep their answers.
 * Only those queries come from the previous recording: the token hash, the fonts' SHA-256 and
 * the icon ink (KE-131) are the build's own. The files go into [DIR] under the app's
 * `files/lab/`, with `DONE` (time) or `FAILED` (the stack trace).
 * `scripts/record-fixtures.sh <folder> field` starts it and pulls the files.
 */
object FieldRecordLab {
    /** The folder under `files/lab/`. */
    const val DIR = "record/field"

    /** Records into [dir], which it empties first. Returns the text of `DONE` or `FAILED`. */
    fun run(context: Context, dir: File): String {
        dir.mkdirs()
        listOf(DONE, FAILED).forEach { File(dir, it).delete() }
        return try {
            val started = SystemClock.elapsedRealtime()
            // The previous recording first, for its queries: a build without one stops here, not
            // after the run.
            val previous = LabFixtures.open(LabFixtures.METRICS).use { it.readBytes() }
            FieldFormat.checkPrevious(previous)
            val recording = RecordingMetrics(AndroidFieldMetrics(FontBook(context), FieldIconPaths))
            val device = RecordLab.device()
            FieldFormat.Writer(dir, FieldFormat.head(device)).use { writer ->
                FieldRecorder(recording).record(writer)
                FieldFormat.askAgain(previous, recording)
                val fonts = RecordLab.fontHashes(context)
                writer.metrics(FieldFormat.metrics(recording, device, fonts))
            }
            val seconds = (SystemClock.elapsedRealtime() - started) / MS_PER_S
            val text = "$device\nin $seconds s"
            File(dir, DONE).writeText(text + "\n")
            "$DONE\n$text"
        } catch (e: Throwable) {
            // An Error too (out of memory on a busy emulator): the script waits for FAILED.
            val text = e.stackTraceToString()
            File(dir, FAILED).writeText(text)
            "$FAILED\n$text"
        }
    }

    private const val DONE = "DONE"
    private const val FAILED = "FAILED"
    private const val MS_PER_S = 1000
}
