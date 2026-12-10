package com.alex.karoo.doppio.app.debug

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.util.TypedValue
import android.widget.ScrollView
import android.widget.TextView
import com.alex.karoo.doppio.app.field.AndroidFieldMetrics
import com.alex.karoo.doppio.app.field.FontBook
import com.alex.karoo.doppio.app.field.FontSelfCheck
import com.alex.karoo.doppio.app.field.MetricsDump
import com.alex.karoo.doppio.app.field.gen.IconPathsGen
import java.io.File
import kotlin.concurrent.thread

/**
 * DEBUG BUILDS ONLY: the field lab. The extra `mode` says what it runs. The result is text on
 * the screen, and files in the app's `files/lab/` folder where the mode writes any.
 *
 * - `fonts`: shows the report of [FontSelfCheck].
 * - `metrics`: runs [MetricsDump] on [AndroidFieldMetrics] and shows a summary of its report.
 * - `plans`: runs [PlanPaintLab], which writes `DONE` or `FAILED`.
 * - `bold`: runs [BoldLab] into `files/lab/bold/`, which writes `DONE` or `FAILED`. It needs
 *   no ride.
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
        thread(name = "field-lab") {
            val text = try {
                run(mode)
            } catch (e: Exception) {
                e.stackTraceToString()
            }
            runOnUiThread { result.text = text }
        }
    }

    private fun run(mode: String?): String = when (mode) {
        MODE_FONTS -> fonts()
        MODE_METRICS -> metrics()
        MODE_PLANS -> plans()
        MODE_BOLD -> bold()
        else -> "No such mode: $mode.\nModes: $MODE_FONTS, $MODE_METRICS, $MODE_PLANS, $MODE_BOLD"
    }

    /** The report, a face per paragraph, then the line as the ride log gets it. */
    private fun fonts(): String {
        val report = FontSelfCheck.run(FontBook(this))
        val faces = report.faces.map { (role, face) -> "$role\n$face" }
        return (faces + report.line()).joinToString("\n\n")
    }

    private fun metrics(): String =
        MetricsDump.run(AndroidFieldMetrics(FontBook(this), IconPathsGen), lab).summary()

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

    private companion object {
        const val EXTRA_MODE = "mode"
        const val MODE_FONTS = "fonts"
        const val MODE_METRICS = "metrics"
        const val MODE_PLANS = "plans"
        const val MODE_BOLD = "bold"
        const val TEXT_PX = 20f
        const val PADDING_PX = 16
    }
}
