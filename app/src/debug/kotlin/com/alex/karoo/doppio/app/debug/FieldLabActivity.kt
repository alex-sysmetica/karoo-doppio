package com.alex.karoo.doppio.app.debug

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.util.TypedValue
import android.view.WindowManager
import android.widget.ScrollView
import android.widget.TextView
import com.alex.karoo.doppio.app.field.AndroidFieldMetrics
import com.alex.karoo.doppio.app.field.FieldIconPaths
import com.alex.karoo.doppio.app.field.FontBook
import com.alex.karoo.doppio.app.field.FontSelfCheck
import com.alex.karoo.doppio.app.field.MetricsDump
import java.io.File
import kotlin.concurrent.thread

/**
 * DEBUG BUILDS ONLY: the field lab. The extra `mode` says what it runs. The result is text on
 * the screen, and files in the app's `files/lab/` folder where the mode writes any.
 *
 * - `fonts`: shows the report of [FontSelfCheck], then the lines of [MonoFaceCheck].
 * - `metrics`: runs [MetricsDump] on [AndroidFieldMetrics] and shows a summary of its report.
 * - `plans`: runs [PlanPaintLab], which writes `DONE` or `FAILED`.
 * - `bold`: runs [BoldLab] into `files/lab/bold/`, which writes `DONE` or `FAILED`. It needs
 *   no ride.
 * - `timing`: runs [TimingLab] into `files/lab/timing/`, which writes `timing.tsv` and `DONE`
 *   or `FAILED`; `DONE` opens with the pass limit's verdict. Extras `ticks` and `warmup` (ints)
 *   change its counts. The screen stays on while it runs. Settings › Developer › Debug › Timing
 *   lab starts it too (KE-116); a start while a run is going waits for that run and shows its
 *   result.
 * - `screens`: runs [RecordLab] into `files/lab/record/screens/`, which records the screen
 *   fixtures from the code and writes `DONE` or `FAILED` (KE-123). The screen stays on while it
 *   runs.
 * - `field`: runs [FieldRecordLab] into `files/lab/record/field/`, which records the field
 *   fixtures from the code and writes `DONE` or `FAILED` (KE-123). The screen stays on.
 *
 * Start it with `am start -S`: without it, a second start can show the first one's result.
 */
class FieldLabActivity : Activity() {
    private val lab: File get() = File(filesDir, "lab")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val result = TextView(this).apply {
            setBackgroundColor(Color.WHITE)
            setTextColor(Color.BLACK)
            setTextSize(TypedValue.COMPLEX_UNIT_PX, TEXT_PX)
            setPadding(PADDING_PX, PADDING_PX, PADDING_PX, PADDING_PX)
        }
        setContentView(ScrollView(this).apply { addView(result) })
        val mode = intent.getStringExtra(EXTRA_MODE)
        result.text = mode
        val keepOn = mode == MODE_TIMING || mode == MODE_SCREENS || mode == MODE_FIELD
        if (keepOn) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val fresh = savedInstanceState == null
        thread(name = "field-lab") {
            val text = try {
                run(mode, fresh)
            } catch (e: Exception) {
                e.stackTraceToString()
            }
            runOnUiThread {
                result.text = text
                if (keepOn) window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
    }

    private fun run(mode: String?, fresh: Boolean): String = when (mode) {
        MODE_FONTS -> fonts()
        MODE_METRICS -> metrics()
        MODE_PLANS -> plans()
        MODE_BOLD -> bold()
        MODE_TIMING -> timing(fresh)
        MODE_SCREENS -> RecordLab.run(this, File(lab, RecordLab.DIR))
        MODE_FIELD -> FieldRecordLab.run(this, File(lab, FieldRecordLab.DIR))
        else -> "No such mode: $mode.\nModes: $MODE_FONTS, $MODE_METRICS, $MODE_PLANS, " +
            "$MODE_BOLD, $MODE_TIMING, $MODE_SCREENS, $MODE_FIELD"
    }

    /**
     * The report, a face per paragraph, then the line as the ride log gets it, then the mono
     * face's check.
     */
    private fun fonts(): String {
        val book = FontBook(this)
        val report = FontSelfCheck.run(book)
        val faces = report.faces.map { (role, face) -> "$role\n$face" }
        val mono = runCatching { MonoFaceCheck.run(book).joinToString("\n") }
            .getOrElse { "Mono face (KE-32): the check failed, $it" }
        return (faces + report.line() + mono).joinToString("\n\n")
    }

    private fun metrics(): String =
        MetricsDump.run(AndroidFieldMetrics(FontBook(this), FieldIconPaths), lab).summary()

    private fun plans(): String {
        PlanPaintLab.run(this, lab)
        return listOf("FAILED", "DONE").map { File(lab, it) }.filter { it.isFile }
            .joinToString("\n") { "${it.name}: ${it.readText()}" }
    }

    private fun bold(): String {
        val dir = File(lab, BoldLab.DIR)
        BoldLab.run(this, dir)
        return listOf("FAILED", "DONE").map { File(dir, it) }.filter { it.isFile }
            .joinToString("\n") { "${it.name}: ${it.readText()}" }
    }

    /**
     * Runs the timing lab, or, when a run is already going (a second press of Settings ›
     * Developer › Debug › Timing lab, a second `am start`), waits for it with the screen kept on
     * and shows its result. A [fresh] `false` start (the activity made again) starts no run: it
     * waits for one that is going, else shows the last result, so DONE is never emptied by a
     * recreation.
     */
    private fun timing(fresh: Boolean): String {
        val dir = File(lab, TimingLab.DIR)
        val ran = fresh && TimingLab.run(
            this,
            dir,
            ticks = intent.getIntExtra(EXTRA_TICKS, TimingLab.TICKS),
            warmup = intent.getIntExtra(EXTRA_WARMUP, TimingLab.WARMUP),
        )
        val waited = !ran && TimingLab.isRunning
        while (TimingLab.isRunning) Thread.sleep(WAIT_MS)
        val note = if (waited) "Waited for the run that was already going.\n" else ""
        return note + listOf("FAILED", "DONE").map { File(dir, it) }.filter { it.isFile }
            .joinToString("\n") { "${it.name}: ${it.readText()}" }
    }

    private companion object {
        const val EXTRA_MODE = "mode"
        const val MODE_FONTS = "fonts"
        const val MODE_METRICS = "metrics"
        const val MODE_PLANS = "plans"
        const val MODE_BOLD = "bold"
        const val MODE_TIMING = "timing"
        const val MODE_SCREENS = "screens"
        const val MODE_FIELD = "field"
        const val EXTRA_TICKS = "ticks"
        const val EXTRA_WARMUP = "warmup"
        const val WAIT_MS = 500L
        const val TEXT_PX = 20f
        const val PADDING_PX = 16
    }
}
