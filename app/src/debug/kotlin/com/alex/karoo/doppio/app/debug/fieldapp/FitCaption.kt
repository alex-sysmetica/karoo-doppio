package com.alex.karoo.doppio.app.debug.fieldapp

import com.alex.karoo.doppio.app.core.field.CellMetrics
import com.alex.karoo.doppio.app.core.field.FitInfo

/** The caption of a Sizes cell: the cell, then one line of what the fit decided. */
object FitCaption {
    fun cell(m: CellMetrics): String =
        "${if (m.derived) "≈ " else ""}${m.key} · value ${m.valueSize} px"

    /** [pair]: the field has a second value to fit. */
    fun fit(fit: FitInfo, pair: Boolean): String {
        val main = "main ${fit.main} px"
        if (!pair) return main
        val text = fit.secondText ?: return "$main · dropped"
        val parts = mutableListOf("$main · second ${fit.second} px")
        // A drawn second value: steps 2 to 4 are without its decimals (Baseline's 3 and 4 also
        // hold the main or the second at its floor); a dropped one has no text.
        when (fit.step) {
            SHORTENED -> parts += "shortened"
            MAIN_HELD -> parts += "shortened, main held"
            AT_FLOOR -> parts += "shortened, second at its floor"
        }
        if (fit.stepDown > 0) parts += "stepped down ${fit.stepDown}"
        if (text == "--") parts += "--"
        return parts.joinToString(", ")
    }

    private const val SHORTENED = 2
    private const val MAIN_HELD = 3
    private const val AT_FLOOR = 4
}
